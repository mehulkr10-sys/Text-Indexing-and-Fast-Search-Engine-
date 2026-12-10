package com.textsearch.repositories;

import com.textsearch.database.DatabaseManager;
import com.textsearch.models.IndexingLogEntry;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Repository for {@code indexing_logs} table tracking rebuilds, incremental updates, and validations.
 */
public class AnalyticsRepository {
    private final DatabaseManager db;

    public AnalyticsRepository(DatabaseManager db) {
        this.db = db;
    }

    public void logIndexingOperation(String action, int docCount, int termCount, double durationMs,
                                       String status, String details) throws SQLException {
        db.executeInTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("""
                    INSERT INTO indexing_logs(action, document_count, term_count, duration_ms, status, details)
                    VALUES(?, ?, ?, ?, ?, ?)
                    """)) {
                ps.setString(1, action);
                ps.setInt(2, docCount);
                ps.setInt(3, termCount);
                ps.setDouble(4, durationMs);
                ps.setString(5, status);
                ps.setString(6, details);
                ps.executeUpdate();
            }
            return null;
        });
    }

    public List<IndexingLogEntry> findRecentLogs(int limit) throws SQLException {
        return db.execute(conn -> {
            List<IndexingLogEntry> logs = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT id, action, document_count, term_count, duration_ms, status, details, created_at FROM indexing_logs ORDER BY id DESC LIMIT ?")) {
                ps.setInt(1, limit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        logs.add(new IndexingLogEntry(
                                rs.getLong("id"),
                                rs.getString("action"),
                                rs.getInt("document_count"),
                                rs.getInt("term_count"),
                                rs.getDouble("duration_ms"),
                                rs.getString("status"),
                                rs.getString("details"),
                                rs.getString("created_at")
                        ));
                    }
                }
            }
            return logs;
        });
    }
}
