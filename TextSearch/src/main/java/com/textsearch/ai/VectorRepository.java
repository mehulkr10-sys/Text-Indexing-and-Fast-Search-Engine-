package com.textsearch.ai;

import com.textsearch.database.DatabaseManager;
import java.nio.ByteBuffer;
import java.sql.SQLException;
import java.util.List;
import java.util.function.Consumer;

public final class VectorRepository {
    public record Passage(String text, float[] vector) {}
    public record Evidence(long id, String name, String path, int ordinal, Passage passage) {}
    private final DatabaseManager db;

    public VectorRepository(DatabaseManager db) { this.db = db; }

    public boolean current(long id, String hash, String model, int dimensions) throws SQLException {
        return db.execute(c -> {
            try (var st = c.prepareStatement("""
                    SELECT 1 FROM document_vectors WHERE document_id=? AND content_hash=? AND model=? AND dimensions=? LIMIT 1
                    """)) {
                st.setLong(1, id); st.setString(2, hash); st.setString(3, model); st.setInt(4, dimensions);
                try (var rs = st.executeQuery()) { return rs.next(); }
            }
        });
    }

    public boolean replace(long id, String hash, String model, List<Passage> passages) throws SQLException {
        if (passages.isEmpty()) throw new IllegalArgumentException("Cannot persist an empty vector index.");
        int dimensions = passages.get(0).vector().length;
        return db.executeInTransaction(c -> {
            try (var check = c.prepareStatement("SELECT 1 FROM documents WHERE id=? AND sha256=?")) {
                check.setLong(1, id); check.setString(2, hash);
                try (var rs = check.executeQuery()) { if (!rs.next()) return false; }
            }
            try (var del = c.prepareStatement("DELETE FROM document_vectors WHERE document_id=? AND model=?")) {
                del.setLong(1, id); del.setString(2, model); del.executeUpdate();
            }
            try (var st = c.prepareStatement("INSERT INTO document_vectors VALUES (?,?,?,?,?,?,?)")) {
                int ordinal = 0;
                for (var passage : passages) {
                    if (dimensions == 0 || passage.vector.length != dimensions) throw new SQLException("Embedding dimensions changed during indexing.");
                    ByteBuffer bytes = ByteBuffer.allocate(dimensions * Float.BYTES);
                    for (float value : passage.vector) {
                        if (!Float.isFinite(value)) throw new SQLException("Invalid embedding.");
                        bytes.putFloat(value);
                    }
                    st.setLong(1, id); st.setString(2, model); st.setString(3, hash); st.setInt(4, ordinal++);
                    st.setString(5, passage.text); st.setInt(6, dimensions); st.setBytes(7, bytes.array()); st.executeUpdate();
                }
            }
            return true;
        });
    }

    public void scan(String model, int dimensions, Consumer<Evidence> visitor) throws SQLException {
        scan(model, dimensions, null, visitor);
    }

    void scan(String model, int dimensions, Long documentId, Consumer<Evidence> visitor) throws SQLException {
        scan(model, dimensions, documentId, -1, -1, Integer.MAX_VALUE, visitor);
    }

    void scan(String model, int dimensions, Long documentId, long afterId, int afterOrdinal, int limit,
              Consumer<Evidence> visitor) throws SQLException {
        db.execute(c -> {
            String sql = """
                    SELECT d.id,d.name,d.file_path,v.ordinal,v.passage,v.vector FROM document_vectors v
                    JOIN documents d ON d.id=v.document_id AND d.sha256=v.content_hash
                    WHERE v.model=? AND v.dimensions=? AND (d.id,v.ordinal)>(?,?)
                    """;
            try (var st = c.prepareStatement(sql + (documentId == null ? "" : " AND d.id=?") + " ORDER BY d.id,v.ordinal LIMIT ?")) {
                st.setString(1, model); st.setInt(2, dimensions);
                st.setLong(3, afterId); st.setInt(4, afterOrdinal);
                if (documentId != null) st.setLong(5, documentId);
                st.setInt(documentId == null ? 5 : 6, limit);
                try (var rs = st.executeQuery()) {
                    while (rs.next()) {
                        if (Thread.currentThread().isInterrupted()) throw new SQLException("Retrieval stopped.");
                        var bytes = ByteBuffer.wrap(rs.getBytes(6));
                        if (bytes.remaining() != dimensions * Float.BYTES) throw new SQLException("Damaged vector data.");
                        var vector = new float[dimensions];
                        bytes.asFloatBuffer().get(vector);
                        visitor.accept(new Evidence(rs.getLong(1), rs.getString(2), rs.getString(3),
                                rs.getInt(4), new Passage(rs.getString(5), vector)));
                    }
                }
            }
            return null;
        });
    }
}
