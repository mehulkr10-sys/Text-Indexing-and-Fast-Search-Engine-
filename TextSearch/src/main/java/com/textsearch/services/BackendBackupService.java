package com.textsearch.services;

import com.textsearch.config.AppConfig;
import com.textsearch.database.DatabaseManager;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Manages SQLite database backups and restores.
 */
public class BackendBackupService {
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private final DatabaseManager db;

    public BackendBackupService(DatabaseManager db) {
        this.db = db;
    }

    public Path createBackup(Path customDestination) throws SQLException, IOException {
        Path dest = customDestination != null
                ? customDestination
                : AppConfig.BACKUPS_DIR.resolve("textsearch_backup_" + LocalDateTime.now().format(TS) + ".db");
        Files.createDirectories(dest.getParent());
        db.backupTo(dest);
        return dest;
    }

    public void restoreBackup(Path sourceFile) throws SQLException, IOException {
        db.restoreFrom(sourceFile);
    }
}
