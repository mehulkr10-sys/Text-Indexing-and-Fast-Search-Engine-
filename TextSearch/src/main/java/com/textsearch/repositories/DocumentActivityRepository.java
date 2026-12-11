package com.textsearch.repositories;

import com.textsearch.database.DatabaseManager;
import java.sql.SQLException;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

public final class DocumentActivityRepository {
    public record Activity(boolean favorite, long openedAt, int openCount) {}
    private final DatabaseManager db;

    public DocumentActivityRepository(DatabaseManager db) {
        this.db = db;
    }

    public Map<Long, Activity> load() throws SQLException {
        return db.execute(conn -> {
            var result = new HashMap<Long, Activity>();
            try (var st = conn.createStatement();
                 var rows = st.executeQuery("SELECT document_id, favorite, opened_at, open_count FROM document_activity")) {
                while (rows.next()) result.put(rows.getLong(1),
                        new Activity(rows.getBoolean(2), rows.getLong(3), rows.getInt(4)));
            }
            return result;
        });
    }

    public void favorite(Collection<Long> ids, boolean value) throws SQLException {
        db.executeInTransaction(conn -> {
            try (var st = conn.prepareStatement("""
                    INSERT INTO document_activity(document_id, favorite) VALUES (?, ?)
                    ON CONFLICT(document_id) DO UPDATE SET favorite=excluded.favorite
                    """)) {
                for (long id : ids) {
                    st.setLong(1, id);
                    st.setBoolean(2, value);
                    st.addBatch();
                }
                st.executeBatch();
            }
            return null;
        });
    }

    public void opened(long id) throws SQLException {
        db.execute(conn -> {
            try (var st = conn.prepareStatement("""
                    INSERT INTO document_activity(document_id, opened_at, open_count) VALUES (?, ?, 1)
                    ON CONFLICT(document_id) DO UPDATE SET opened_at=excluded.opened_at, open_count=open_count+1
                    """)) {
                st.setLong(1, id);
                st.setLong(2, System.currentTimeMillis());
                st.executeUpdate();
            }
            return null;
        });
    }
}
