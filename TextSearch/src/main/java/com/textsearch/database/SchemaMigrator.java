package com.textsearch.database;

import com.textsearch.utils.HashUtils;

import java.sql.*;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Handles SQLite schema initialization, schema versioning (PRAGMA user_version),
 * and non-destructive migrations from earlier database versions.
 */
public final class SchemaMigrator {
    public static final int CURRENT_SCHEMA_VERSION = 5;

    private SchemaMigrator() {
    }

    public static void migrate(Connection conn) throws SQLException {
        int version = getUserVersion(conn);
        if (version < 1) {
            migrateToV1(conn);
            setUserVersion(conn, 1);
        }
        if (version < 2) {
            boolean autoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try (Statement st = conn.createStatement()) {
                st.execute("""
                        CREATE TABLE document_activity (
                            document_id INTEGER PRIMARY KEY REFERENCES documents(id) ON DELETE CASCADE,
                            favorite INTEGER NOT NULL DEFAULT 0,
                            opened_at INTEGER,
                            open_count INTEGER NOT NULL DEFAULT 0
                        )
                        """);
                st.execute("CREATE TABLE watched_folders (path TEXT PRIMARY KEY, paused INTEGER NOT NULL DEFAULT 0)");
                st.execute("""
                        CREATE TABLE duplicate_locations (
                            path TEXT PRIMARY KEY, document_id INTEGER NOT NULL REFERENCES documents(id) ON DELETE CASCADE,
                            sha256 TEXT NOT NULL, bytes INTEGER NOT NULL
                        )
                        """);
                st.execute("""
                        CREATE TABLE watched_files (
                            path TEXT PRIMARY KEY, root TEXT NOT NULL REFERENCES watched_folders(path) ON DELETE CASCADE,
                            modified INTEGER NOT NULL, size INTEGER NOT NULL
                        )
                        """);
                setUserVersion(conn, 2);
                conn.commit();
            } catch (SQLException error) {
                conn.rollback();
                throw error;
            } finally {
                conn.setAutoCommit(autoCommit);
            }
        }
        if (version < 3) migrateVectors(conn);
        if (version < 4) {
            boolean autoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try (var st = conn.createStatement()) {
                st.execute("CREATE TABLE conversation_turns(id INTEGER PRIMARY KEY, session TEXT NOT NULL, question TEXT NOT NULL, answer TEXT NOT NULL)");
                st.execute("CREATE INDEX turns_by_session ON conversation_turns(session,id)");
                st.execute("""
                        CREATE TABLE document_summaries(document_id INTEGER REFERENCES documents(id) ON DELETE CASCADE,
                        hash TEXT NOT NULL, style TEXT NOT NULL, model TEXT NOT NULL, summary TEXT NOT NULL,
                        PRIMARY KEY(document_id,style,model))
                        """);
                setUserVersion(conn, 4);
                conn.commit();
            } catch (SQLException error) { conn.rollback(); throw error; }
            finally { conn.setAutoCommit(autoCommit); }
        }
        if (version < 5) refreshIndexesUsingPreviousDefaults(conn);
    }

    private static void refreshIndexesUsingPreviousDefaults(Connection conn) throws SQLException {
        boolean autoCommit = conn.getAutoCommit();
        conn.setAutoCommit(false);
        try (var statement = conn.createStatement()) {
            // A missing preference used to enable filtering. Existing explicit choices keep their index.
            boolean usesDefault;
            try (var result = statement.executeQuery(
                    "SELECT 1 FROM application_settings WHERE setting_key='pipeline.remove_stopwords'")) {
                usesDefault = !result.next();
            }
            if (usesDefault) {
                statement.executeUpdate("DELETE FROM postings");
                statement.executeUpdate("DELETE FROM terms");
            }
            setUserVersion(conn, 5);
            conn.commit();
        } catch (SQLException failure) {
            conn.rollback();
            throw failure;
        } finally {
            conn.setAutoCommit(autoCommit);
        }
    }

    private static void migrateVectors(Connection conn) throws SQLException {
        boolean autoCommit = conn.getAutoCommit();
        conn.setAutoCommit(false);
        try (var st = conn.createStatement()) {
            st.execute("""
                    CREATE TABLE document_vectors (
                        document_id INTEGER NOT NULL REFERENCES documents(id) ON DELETE CASCADE,
                        model TEXT NOT NULL, content_hash TEXT NOT NULL, ordinal INTEGER NOT NULL,
                        passage TEXT NOT NULL, dimensions INTEGER NOT NULL, vector BLOB NOT NULL,
                        PRIMARY KEY(document_id,model,ordinal)
                    )
                    """);
            st.execute("CREATE INDEX vectors_by_model ON document_vectors(model,document_id)");
            setUserVersion(conn, 3);
            conn.commit();
        } catch (SQLException error) {
            conn.rollback();
            throw error;
        } finally { conn.setAutoCommit(autoCommit); }
    }

    public static int getUserVersion(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("PRAGMA user_version")) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private static void setUserVersion(Connection conn, int version) throws SQLException {
        try (Statement st = conn.createStatement()) {
            st.execute("PRAGMA user_version = " + version);
        }
    }

    private static void migrateToV1(Connection conn) throws SQLException {
        boolean oldAutoCommit = conn.getAutoCommit();
        conn.setAutoCommit(false);
        try {
            boolean hasLegacyDocs = tableExists(conn, "documents") && !columnExists(conn, "documents", "file_path");
            boolean hasLegacyHistory = tableExists(conn, "history");

            if (hasLegacyDocs) {
                try (Statement st = conn.createStatement()) {
                    st.execute("ALTER TABLE documents RENAME TO documents_legacy");
                }
            }
            if (hasLegacyHistory && !tableExists(conn, "search_history")) {
                try (Statement st = conn.createStatement()) {
                    st.execute("ALTER TABLE history RENAME TO history_legacy");
                }
            }

            createV1TablesAndIndexes(conn);

            if (hasLegacyDocs) {
                copyLegacyDocuments(conn);
                try (Statement st = conn.createStatement()) {
                    st.execute("DROP TABLE documents_legacy");
                }
            }
            if (hasLegacyHistory && tableExists(conn, "history_legacy")) {
                try (Statement st = conn.createStatement()) {
                    st.execute("""
                            INSERT INTO search_history(query, mode, result_count, execution_time_ms, created_at)
                            SELECT COALESCE(query, ''), COALESCE(mode, 'All Words'), 0, 0.0,
                                   COALESCE(created, CURRENT_TIMESTAMP)
                            FROM history_legacy
                            """);
                    st.execute("DROP TABLE history_legacy");
                }
            }

            conn.commit();
        } catch (SQLException ex) {
            conn.rollback();
            throw ex;
        } finally {
            conn.setAutoCommit(oldAutoCommit);
        }
    }

    private static void createV1TablesAndIndexes(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement()) {
            st.execute("""
                    CREATE TABLE IF NOT EXISTS documents (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        name TEXT NOT NULL,
                        file_path TEXT UNIQUE,
                        file_type TEXT NOT NULL DEFAULT 'TXT',
                        file_size INTEGER NOT NULL DEFAULT 0,
                        sha256 TEXT,
                        word_count INTEGER NOT NULL DEFAULT 0,
                        category TEXT NOT NULL DEFAULT 'General',
                        body TEXT NOT NULL,
                        indexed_at TEXT,
                        created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);

            st.execute("""
                    CREATE TABLE IF NOT EXISTS terms (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        term TEXT NOT NULL UNIQUE,
                        document_frequency INTEGER NOT NULL DEFAULT 0,
                        total_frequency INTEGER NOT NULL DEFAULT 0
                    )
                    """);

            st.execute("""
                    CREATE TABLE IF NOT EXISTS postings (
                        term_id INTEGER NOT NULL,
                        document_id INTEGER NOT NULL,
                        frequency INTEGER NOT NULL DEFAULT 0,
                        positions TEXT NOT NULL,
                        PRIMARY KEY (term_id, document_id),
                        FOREIGN KEY (term_id) REFERENCES terms(id) ON DELETE CASCADE,
                        FOREIGN KEY (document_id) REFERENCES documents(id) ON DELETE CASCADE
                    )
                    """);

            st.execute("""
                    CREATE TABLE IF NOT EXISTS search_history (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        query TEXT NOT NULL,
                        mode TEXT NOT NULL,
                        result_count INTEGER NOT NULL DEFAULT 0,
                        execution_time_ms REAL NOT NULL DEFAULT 0.0,
                        created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);

            st.execute("""
                    CREATE TABLE IF NOT EXISTS search_statistics (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        keyword TEXT NOT NULL UNIQUE,
                        search_count INTEGER NOT NULL DEFAULT 1,
                        last_searched_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);

            st.execute("""
                    CREATE TABLE IF NOT EXISTS document_tags (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        document_id INTEGER NOT NULL,
                        tag TEXT NOT NULL,
                        UNIQUE (document_id, tag),
                        FOREIGN KEY (document_id) REFERENCES documents(id) ON DELETE CASCADE
                    )
                    """);

            st.execute("""
                    CREATE TABLE IF NOT EXISTS application_settings (
                        setting_key TEXT PRIMARY KEY,
                        setting_value TEXT NOT NULL,
                        updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);

            st.execute("""
                    CREATE TABLE IF NOT EXISTS indexing_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        action TEXT NOT NULL,
                        document_count INTEGER NOT NULL DEFAULT 0,
                        term_count INTEGER NOT NULL DEFAULT 0,
                        duration_ms REAL NOT NULL DEFAULT 0.0,
                        status TEXT NOT NULL,
                        details TEXT,
                        created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);

            // Indexes for query & join performance
            st.execute("CREATE INDEX IF NOT EXISTS idx_documents_sha256 ON documents(sha256)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_documents_file_type ON documents(file_type)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_documents_created_at ON documents(created_at DESC)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_terms_term ON terms(term)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_postings_doc_id ON postings(document_id)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_search_history_created ON search_history(created_at DESC)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_search_stats_count ON search_statistics(search_count DESC)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_doc_tags_doc_id ON document_tags(document_id)");
        }
    }

    private static void copyLegacyDocuments(Connection conn) throws SQLException {
        String selectSql = "SELECT id, name, body, source FROM documents_legacy";
        String insertSql = """
                INSERT INTO documents(id, name, file_path, file_type, file_size, sha256, word_count, category, body)
                VALUES(?, ?, ?, ?, ?, ?, ?, 'General', ?)
                """;
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(selectSql);
             PreparedStatement ps = conn.prepareStatement(insertSql)) {
            while (rs.next()) {
                long id = rs.getLong("id");
                String name = rs.getString("name");
                String body = rs.getString("body");
                String source = rs.getString("source");
                String type = inferType(name, source);
                long size = body == null ? 0 : body.length();
                String hash = HashUtils.sha256(body == null ? "" : body);
                int wordCount = body == null || body.isBlank() ? 0 : body.trim().split("\\s+").length;

                ps.setLong(1, id);
                ps.setString(2, name);
                ps.setString(3, source);
                ps.setString(4, type);
                ps.setLong(5, size);
                ps.setString(6, hash);
                ps.setInt(7, wordCount);
                ps.setString(8, body == null ? "" : body);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private static String inferType(String name, String source) {
        String check = (source != null ? source : (name != null ? name : "")).toLowerCase(Locale.ROOT);
        if (check.endsWith(".pdf")) return "PDF";
        if (check.endsWith(".docx")) return "DOCX";
        if (check.endsWith(".csv")) return "CSV";
        if (check.endsWith(".md") || check.endsWith(".markdown")) return "MD";
        if (check.endsWith(".html") || check.endsWith(".htm")) return "HTML";
        return "TXT";
    }

    private static boolean tableExists(Connection conn, String tableName) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT 1 FROM sqlite_master WHERE type='table' AND name=?")) {
            ps.setString(1, tableName);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static boolean columnExists(Connection conn, String tableName, String columnName) throws SQLException {
        Set<String> cols = new HashSet<>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("PRAGMA table_info(" + tableName + ")")) {
            while (rs.next()) {
                cols.add(rs.getString("name").toLowerCase(Locale.ROOT));
            }
        }
        return cols.contains(columnName.toLowerCase(Locale.ROOT));
    }
}
