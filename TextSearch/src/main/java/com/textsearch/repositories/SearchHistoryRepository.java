package com.textsearch.repositories;

import com.textsearch.database.DatabaseManager;
import com.textsearch.models.SearchHistoryEntry;

import java.sql.*;
import java.util.*;

/**
 * Repository for {@code search_history} and {@code search_statistics} tables.
 */
public class SearchHistoryRepository {
    private final DatabaseManager db;

    public SearchHistoryRepository(DatabaseManager db) {
        this.db = db;
    }

    public void recordSearch(String query, String mode, int resultCount, double executionTimeMs, List<String> keywords)
            throws SQLException {
        db.executeInTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("""
                    INSERT INTO search_history(query, mode, result_count, execution_time_ms)
                    VALUES(?, ?, ?, ?)
                    """)) {
                ps.setString(1, query);
                ps.setString(2, mode);
                ps.setInt(3, resultCount);
                ps.setDouble(4, executionTimeMs);
                ps.executeUpdate();
            }

            if (keywords != null && !keywords.isEmpty()) {
                try (PreparedStatement statPs = conn.prepareStatement("""
                        INSERT INTO search_statistics(keyword, search_count, last_searched_at)
                        VALUES(?, 1, CURRENT_TIMESTAMP)
                        ON CONFLICT(keyword) DO UPDATE SET
                            search_count = search_count + 1,
                            last_searched_at = CURRENT_TIMESTAMP
                        """)) {
                    Set<String> unique = new LinkedHashSet<>(keywords);
                    for (String kw : unique) {
                        if (kw != null && !kw.isBlank()) {
                            statPs.setString(1, kw.trim());
                            statPs.addBatch();
                        }
                    }
                    statPs.executeBatch();
                }
            }
            return null;
        });
    }

    public List<SearchHistoryEntry> findAll(String queryFilter, String modeFilter, int limit) throws SQLException {
        return db.execute(conn -> {
            StringBuilder sql = new StringBuilder(
                    "SELECT id, query, mode, result_count, execution_time_ms, created_at FROM search_history WHERE 1=1");
            List<Object> params = new ArrayList<>();
            if (queryFilter != null && !queryFilter.isBlank()) {
                sql.append(" AND LOWER(query) LIKE ?");
                params.add("%" + queryFilter.trim().toLowerCase(Locale.ROOT) + "%");
            }
            if (modeFilter != null && !modeFilter.isBlank() && !"All".equalsIgnoreCase(modeFilter)) {
                sql.append(" AND LOWER(mode) = ?");
                params.add(modeFilter.trim().toLowerCase(Locale.ROOT));
            }
            sql.append(" ORDER BY id DESC LIMIT ?");
            params.add(limit > 0 ? limit : 500);

            List<SearchHistoryEntry> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                for (int i = 0; i < params.size(); i++) {
                    Object p = params.get(i);
                    if (p instanceof Integer intVal) {
                        ps.setInt(i + 1, intVal);
                    } else {
                        ps.setString(i + 1, p.toString());
                    }
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(new SearchHistoryEntry(
                                rs.getLong("id"),
                                rs.getString("query"),
                                rs.getString("mode"),
                                rs.getInt("result_count"),
                                rs.getDouble("execution_time_ms"),
                                rs.getString("created_at")
                        ));
                    }
                }
            }
            return list;
        });
    }

    public List<String> findRecentUniqueQueries(String prefix, int limit) throws SQLException {
        return db.execute(conn -> {
            List<String> list = new ArrayList<>();
            String sql = """
                    SELECT query, MAX(id) AS latest_id
                    FROM search_history
                    WHERE LOWER(query) LIKE ?
                    GROUP BY query
                    ORDER BY latest_id DESC
                    LIMIT ?
                    """;
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                String p = prefix == null ? "" : prefix.trim().toLowerCase(Locale.ROOT);
                ps.setString(1, p + "%");
                ps.setInt(2, limit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(rs.getString(1));
                    }
                }
            }
            return list;
        });
    }

    public Map<String, Integer> findTopKeywords(int limit) throws SQLException {
        return db.execute(conn -> {
            Map<String, Integer> map = new LinkedHashMap<>();
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT keyword, search_count FROM search_statistics ORDER BY search_count DESC, last_searched_at DESC LIMIT ?")) {
                ps.setInt(1, limit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        map.put(rs.getString(1), rs.getInt(2));
                    }
                }
            }
            return map;
        });
    }

    public Map<String, Integer> findDailySearchCounts(int daysLimit) throws SQLException {
        return db.execute(conn -> {
            Map<String, Integer> map = new LinkedHashMap<>();
            String sql = """
                    SELECT substr(created_at, 1, 10) AS day_str, COUNT(*) AS cnt
                    FROM search_history
                    GROUP BY day_str
                    ORDER BY day_str DESC
                    LIMIT ?
                    """;
            List<Map.Entry<String, Integer>> rows = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, daysLimit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        rows.add(Map.entry(rs.getString(1), rs.getInt(2)));
                    }
                }
            }
            Collections.reverse(rows);
            for (var e : rows) {
                map.put(e.getKey(), e.getValue());
            }
            return map;
        });
    }

    public int countTotalSearches() throws SQLException {
        return db.execute(conn -> {
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM search_history")) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        });
    }

    public double averageExecutionTimeMs() throws SQLException {
        return db.execute(conn -> {
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT COALESCE(AVG(execution_time_ms), 0.0) FROM search_history")) {
                return rs.next() ? rs.getDouble(1) : 0.0;
            }
        });
    }

    public void deleteById(long id) throws SQLException {
        db.executeInTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM search_history WHERE id = ?")) {
                ps.setLong(1, id);
                ps.executeUpdate();
            }
            return null;
        });
    }

    public void clearAll() throws SQLException {
        db.executeInTransaction(conn -> {
            try (Statement st = conn.createStatement()) {
                st.execute("DELETE FROM search_history");
                st.execute("DELETE FROM search_statistics");
            }
            return null;
        });
    }
}
