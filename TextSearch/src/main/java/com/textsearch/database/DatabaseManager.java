package com.textsearch.database;

import com.textsearch.utils.AppLogger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.*;

/**
 * Thread-safe SQLite database connection manager supporting transactions, integrity checks,
 * online backups, and safe restore operations.
 */
public class DatabaseManager implements AutoCloseable {
    @FunctionalInterface
    public interface SqlTask<T> {
        T execute(Connection conn) throws SQLException;
    }

    private final Path dbPath;
    private final Object lock = new Object();
    private Connection connection;

    public DatabaseManager(Path dbPath) throws SQLException, IOException {
        this.dbPath = dbPath.toAbsolutePath().normalize();
        if (this.dbPath.getParent() != null) {
            Files.createDirectories(this.dbPath.getParent());
        }
        openConnection();
    }

    private void openConnection() throws SQLException {
        String url = "jdbc:sqlite:" + dbPath;
        this.connection = DriverManager.getConnection(url);
        try (Statement st = connection.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON");
            st.execute("PRAGMA busy_timeout = 5000");
            st.execute("PRAGMA journal_mode = WAL");
            st.execute("PRAGMA synchronous = NORMAL");
        }
        SchemaMigrator.migrate(this.connection);
        AppLogger.info(DatabaseManager.class, "Initialized SQLite database at " + dbPath);
    }

    public Path getDbPath() {
        return dbPath;
    }

    public <T> T execute(SqlTask<T> task) throws SQLException {
        synchronized (lock) {
            ensureOpen();
            return task.execute(connection);
        }
    }

    public <T> T executeInTransaction(SqlTask<T> task) throws SQLException {
        synchronized (lock) {
            ensureOpen();
            boolean oldAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                T result = task.execute(connection);
                connection.commit();
                return result;
            } catch (Throwable ex) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                if (ex instanceof SQLException sqlEx) {
                    throw sqlEx;
                }
                throw new SQLException("Transaction aborted: " + ex.getMessage(), ex);
            } finally {
                connection.setAutoCommit(oldAutoCommit);
            }
        }
    }

    private void ensureOpen() throws SQLException {
        if (connection == null || connection.isClosed()) {
            openConnection();
        }
    }

    public long getDatabaseSizeBytes() {
        synchronized (lock) {
            try {
                long total = Files.exists(dbPath) ? Files.size(dbPath) : 0L;
                Path wal = Path.of(dbPath.toString() + "-wal");
                if (Files.exists(wal)) {
                    total += Files.size(wal);
                }
                return total;
            } catch (IOException e) {
                return 0L;
            }
        }
    }

    public boolean checkIntegrity(StringBuilder detailsOut) throws SQLException {
        synchronized (lock) {
            ensureOpen();
            boolean ok = true;
            try (Statement st = connection.createStatement();
                 ResultSet rs = st.executeQuery("PRAGMA integrity_check")) {
                while (rs.next()) {
                    String msg = rs.getString(1);
                    if (!"ok".equalsIgnoreCase(msg)) {
                        ok = false;
                        if (detailsOut != null) {
                            detailsOut.append("Integrity: ").append(msg).append('\n');
                        }
                    }
                }
            }
            try (Statement st = connection.createStatement();
                 ResultSet rs = st.executeQuery("PRAGMA foreign_key_check")) {
                while (rs.next()) {
                    ok = false;
                    if (detailsOut != null) {
                        detailsOut.append("Foreign key violation in table ").append(rs.getString(1)).append('\n');
                    }
                }
            }
            if (ok && detailsOut != null) {
                detailsOut.append("SQLite PRAGMA integrity_check and foreign_key_check passed.");
            }
            return ok;
        }
    }

    public void backupTo(Path destinationFile) throws SQLException, IOException {
        synchronized (lock) {
            ensureOpen();
            Path dest = destinationFile.toAbsolutePath().normalize();
            if (dest.getParent() != null) {
                Files.createDirectories(dest.getParent());
            }
            Files.deleteIfExists(dest);
            String escaped = dest.toString().replace("'", "''");
            try (Statement st = connection.createStatement()) {
                st.execute("VACUUM INTO '" + escaped + "'");
            }
            AppLogger.info(DatabaseManager.class, "Database backed up to " + dest);
        }
    }

    public void restoreFrom(Path backupFile) throws SQLException, IOException {
        synchronized (lock) {
            Path src = backupFile.toAbsolutePath().normalize();
            if (!Files.exists(src) || !Files.isRegularFile(src)) {
                throw new IOException("Backup file does not exist: " + src);
            }
            // Verify backup file is a valid SQLite DB before overwriting active DB
            try (Connection probe = DriverManager.getConnection("jdbc:sqlite:" + src);
                 Statement st = probe.createStatement();
                 ResultSet rs = st.executeQuery("PRAGMA integrity_check")) {
                if (!rs.next() || !"ok".equalsIgnoreCase(rs.getString(1))) {
                    throw new IOException("Selected backup file failed SQLite integrity verification.");
                }
            }

            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
            Files.deleteIfExists(Path.of(dbPath.toString() + "-wal"));
            Files.deleteIfExists(Path.of(dbPath.toString() + "-shm"));
            Files.copy(src, dbPath, StandardCopyOption.REPLACE_EXISTING);
            openConnection();
            AppLogger.info(DatabaseManager.class, "Database restored from " + src);
        }
    }

    @Override
    public void close() throws SQLException {
        synchronized (lock) {
            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
        }
    }
}
