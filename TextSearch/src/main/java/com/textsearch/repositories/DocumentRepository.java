package com.textsearch.repositories;

import com.textsearch.database.DatabaseManager;
import com.textsearch.models.DocumentRecord;

import java.sql.*;
import java.util.*;

/**
 * Repository for CRUD operations on {@code documents} and {@code document_tags} tables.
 */
public class DocumentRepository {
    private final DatabaseManager db;

    public DocumentRepository(DatabaseManager db) {
        this.db = db;
    }

    public DocumentRecord upsert(DocumentRecord doc) throws SQLException {
        return db.executeInTransaction(conn -> {
            Long existingId = findIdByPathOrHash(conn, doc.filePath(), doc.sha256());
            long docId;
            if (existingId != null) {
                docId = existingId;
                String updateSql = """
                        UPDATE documents
                        SET name = ?, file_path = ?, file_type = ?, file_size = ?, sha256 = ?,
                            word_count = ?, category = ?, body = ?, indexed_at = COALESCE(?, indexed_at),
                            updated_at = CURRENT_TIMESTAMP
                        WHERE id = ?
                        """;
                try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                    ps.setString(1, doc.name());
                    ps.setString(2, doc.filePath());
                    ps.setString(3, doc.displayType());
                    ps.setLong(4, doc.fileSize());
                    ps.setString(5, doc.sha256());
                    ps.setInt(6, doc.wordCount());
                    ps.setString(7, doc.category() == null ? "General" : doc.category());
                    ps.setString(8, doc.body());
                    ps.setString(9, doc.indexedAt());
                    ps.setLong(10, docId);
                    ps.executeUpdate();
                }
            } else {
                String insertSql = """
                        INSERT INTO documents(name, file_path, file_type, file_size, sha256, word_count, category, body, indexed_at)
                        VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """;
                try (PreparedStatement ps = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, doc.name());
                    ps.setString(2, doc.filePath());
                    ps.setString(3, doc.displayType());
                    ps.setLong(4, doc.fileSize());
                    ps.setString(5, doc.sha256());
                    ps.setInt(6, doc.wordCount());
                    ps.setString(7, doc.category() == null ? "General" : doc.category());
                    ps.setString(8, doc.body());
                    ps.setString(9, doc.indexedAt());
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("Failed to retrieve generated document ID.");
                        }
                        docId = keys.getLong(1);
                    }
                }
            }
            replaceTags(conn, docId, doc.tags());
            try (var clear = conn.prepareStatement("DELETE FROM duplicate_locations WHERE path=? OR (document_id=? AND sha256<>?)")) {
                clear.setString(1, doc.filePath());
                clear.setLong(2, docId);
                clear.setString(3, doc.sha256());
                clear.executeUpdate();
            }
            return findByIdInternal(conn, docId);
        });
    }

    public Optional<DocumentRecord> findBySha256(String sha256) throws SQLException {
        if (sha256 == null || sha256.isBlank()) {
            return Optional.empty();
        }
        return db.execute(conn -> {
            String sql = "SELECT * FROM documents WHERE sha256 = ? LIMIT 1";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, sha256);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        long id = rs.getLong("id");
                        return Optional.of(mapRow(rs, loadTags(conn, id)));
                    }
                }
            }
            return Optional.empty();
        });
    }

    public Optional<DocumentRecord> findById(long id) throws SQLException {
        return db.execute(conn -> Optional.ofNullable(findByIdInternal(conn, id)));
    }

    public DocumentRecord correctText(long id, String body, int wordCount) throws SQLException {
        return db.executeInTransaction(conn -> {
            try (var update = conn.prepareStatement("UPDATE documents SET body=?, word_count=?, updated_at=CURRENT_TIMESTAMP WHERE id=?")) {
                update.setString(1, body); update.setInt(2, wordCount); update.setLong(3, id);
                if (update.executeUpdate() != 1) throw new SQLException("Document no longer exists.");
            }
            for (String sql : List.of("DELETE FROM document_vectors WHERE document_id=?", "DELETE FROM document_summaries WHERE document_id=?")) {
                try (var clear = conn.prepareStatement(sql)) { clear.setLong(1, id); clear.executeUpdate(); }
            }
            return findByIdInternal(conn, id);
        });
    }

    public Optional<Long> idAtPath(String path) throws SQLException {
        return db.execute(conn -> {
            try (var st = conn.prepareStatement("SELECT id FROM documents WHERE file_path=?")) {
                st.setString(1, path);
                try (var rs = st.executeQuery()) {
                    return rs.next() ? Optional.of(rs.getLong(1)) : Optional.empty();
                }
            }
        });
    }

    public void recordDuplicate(long originalId, String path, String hash, long bytes) throws SQLException {
        db.execute(conn -> {
            try (var st = conn.prepareStatement("INSERT OR REPLACE INTO duplicate_locations VALUES (?,?,?,?)")) {
                st.setString(1, path);
                st.setLong(2, originalId);
                st.setString(3, hash);
                st.setLong(4, bytes);
                st.executeUpdate();
            }
            return null;
        });
    }

    public List<String> duplicateLocations() throws SQLException {
        return db.execute(conn -> {
            var result = new ArrayList<String>();
            try (var st = conn.createStatement(); var rs = st.executeQuery("""
                    SELECT d.file_path, l.path, l.bytes FROM duplicate_locations l
                    JOIN documents d ON d.id=l.document_id AND d.sha256=l.sha256
                    ORDER BY d.file_path,l.path
                    """)) {
                while (rs.next()) result.add(rs.getString(1) + "\n    " + rs.getString(2) + " (" + rs.getLong(3) + " bytes)");
            }
            return result;
        });
    }

    public List<DocumentRecord> findAll() throws SQLException {
        return db.execute(conn -> {
            Map<Long, List<String>> tagsByDoc = loadAllTags(conn);
            List<DocumentRecord> docs = new ArrayList<>();
            String sql = "SELECT * FROM documents ORDER BY created_at DESC, id DESC";
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery(sql)) {
                while (rs.next()) {
                    long id = rs.getLong("id");
                    docs.add(mapRow(rs, tagsByDoc.getOrDefault(id, List.of())));
                }
            }
            return docs;
        });
    }

    public List<DocumentRecord> findRecent(int limit) throws SQLException {
        return db.execute(conn -> {
            Map<Long, List<String>> tagsByDoc = loadAllTags(conn);
            List<DocumentRecord> docs = new ArrayList<>();
            String sql = "SELECT * FROM documents ORDER BY created_at DESC, id DESC LIMIT ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, limit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        long id = rs.getLong("id");
                        docs.add(mapRow(rs, tagsByDoc.getOrDefault(id, List.of())));
                    }
                }
            }
            return docs;
        });
    }

    public Map<String, Integer> countByFileType() throws SQLException {
        return db.execute(conn -> {
            Map<String, Integer> map = new LinkedHashMap<>();
            String sql = "SELECT file_type, COUNT(*) AS cnt FROM documents GROUP BY file_type ORDER BY cnt DESC";
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery(sql)) {
                while (rs.next()) {
                    map.put(rs.getString("file_type"), rs.getInt("cnt"));
                }
            }
            return map;
        });
    }

    public void rename(long id, String newName) throws SQLException {
        db.executeInTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE documents SET name = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?")) {
                ps.setString(1, newName);
                ps.setLong(2, id);
                ps.executeUpdate();
            }
            return null;
        });
    }

    public void updateMetadata(long id, String category, List<String> tags) throws SQLException {
        db.executeInTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE documents SET category = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?")) {
                ps.setString(1, category == null || category.isBlank() ? "General" : category.trim());
                ps.setLong(2, id);
                ps.executeUpdate();
            }
            replaceTags(conn, id, tags);
            return null;
        });
    }

    public void markIndexed(long id) throws SQLException {
        db.executeInTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE documents SET indexed_at = CURRENT_TIMESTAMP WHERE id = ?")) {
                ps.setLong(1, id);
                ps.executeUpdate();
            }
            return null;
        });
    }

    public void markAllIndexed() throws SQLException {
        db.executeInTransaction(conn -> {
            try (Statement st = conn.createStatement()) {
                st.execute("UPDATE documents SET indexed_at = CURRENT_TIMESTAMP");
            }
            return null;
        });
    }

    public boolean deleteById(long id) throws SQLException {
        return db.executeInTransaction(conn -> {
            int deleted;
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM documents WHERE id = ?")) {
                ps.setLong(1, id);
                deleted = ps.executeUpdate();
            }
            cleanupOrphanedTerms(conn);
            return deleted > 0;
        });
    }

    public int deleteByIds(Collection<Long> ids) throws SQLException {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        return db.executeInTransaction(conn -> {
            int total = 0;
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM documents WHERE id = ?")) {
                for (Long id : ids) {
                    ps.setLong(1, id);
                    total += ps.executeUpdate();
                }
            }
            cleanupOrphanedTerms(conn);
            return total;
        });
    }

    public List<Long> deleteByCategory(String category) throws SQLException {
        return db.executeInTransaction(conn -> {
            List<Long> ids = new ArrayList<>();
            try (PreparedStatement sel = conn.prepareStatement("SELECT id FROM documents WHERE category = ?")) {
                sel.setString(1, category);
                try (ResultSet rs = sel.executeQuery()) {
                    while (rs.next()) {
                        ids.add(rs.getLong(1));
                    }
                }
            }
            if (!ids.isEmpty()) {
                try (PreparedStatement del = conn.prepareStatement("DELETE FROM documents WHERE category = ?")) {
                    del.setString(1, category);
                    del.executeUpdate();
                }
                cleanupOrphanedTerms(conn);
            }
            return ids;
        });
    }

    private void cleanupOrphanedTerms(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement()) {
            st.execute("""
                    UPDATE terms
                    SET document_frequency = (SELECT COUNT(*) FROM postings p WHERE p.term_id = terms.id),
                        total_frequency = COALESCE((SELECT SUM(p.frequency) FROM postings p WHERE p.term_id = terms.id), 0)
                    """);
            st.execute("DELETE FROM terms WHERE id NOT IN (SELECT DISTINCT term_id FROM postings)");
        }
    }

    private Long findIdByPathOrHash(Connection conn, String filePath, String sha256) throws SQLException {
        if (filePath != null && !filePath.isBlank()) {
            try (PreparedStatement ps = conn.prepareStatement("SELECT id FROM documents WHERE file_path = ? LIMIT 1")) {
                ps.setString(1, filePath);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return rs.getLong(1);
                    }
                }
            }
        }
        if (sha256 != null && !sha256.isBlank()) {
            try (PreparedStatement ps = conn.prepareStatement("SELECT id FROM documents WHERE sha256 = ? LIMIT 1")) {
                ps.setString(1, sha256);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return rs.getLong(1);
                    }
                }
            }
        }
        return null;
    }

    private DocumentRecord findByIdInternal(Connection conn, long id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM documents WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs, loadTags(conn, id));
                }
            }
        }
        return null;
    }

    private void replaceTags(Connection conn, long docId, List<String> tags) throws SQLException {
        try (PreparedStatement del = conn.prepareStatement("DELETE FROM document_tags WHERE document_id = ?")) {
            del.setLong(1, docId);
            del.executeUpdate();
        }
        if (tags == null || tags.isEmpty()) {
            return;
        }
        try (PreparedStatement ins = conn.prepareStatement(
                "INSERT OR IGNORE INTO document_tags(document_id, tag) VALUES(?, ?)")) {
            for (String tag : tags) {
                if (tag != null && !tag.isBlank()) {
                    ins.setLong(1, docId);
                    ins.setString(2, tag.trim());
                    ins.addBatch();
                }
            }
            ins.executeBatch();
        }
    }

    private List<String> loadTags(Connection conn, long docId) throws SQLException {
        List<String> tags = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT tag FROM document_tags WHERE document_id = ? ORDER BY tag")) {
            ps.setLong(1, docId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    tags.add(rs.getString(1));
                }
            }
        }
        return tags;
    }

    private Map<Long, List<String>> loadAllTags(Connection conn) throws SQLException {
        Map<Long, List<String>> map = new HashMap<>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT document_id, tag FROM document_tags ORDER BY tag")) {
            while (rs.next()) {
                long docId = rs.getLong(1);
                map.computeIfAbsent(docId, k -> new ArrayList<>()).add(rs.getString(2));
            }
        }
        return map;
    }

    private DocumentRecord mapRow(ResultSet rs, List<String> tags) throws SQLException {
        return new DocumentRecord(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getString("file_path"),
                rs.getString("file_type"),
                rs.getLong("file_size"),
                rs.getString("sha256"),
                rs.getInt("word_count"),
                rs.getString("category"),
                List.copyOf(tags),
                rs.getString("body"),
                rs.getString("indexed_at"),
                rs.getString("created_at"),
                rs.getString("updated_at")
        );
    }
}
