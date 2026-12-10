package com.textsearch.repositories;

import com.textsearch.algorithms.InvertedIndex;
import com.textsearch.algorithms.PostingLinkedList;
import com.textsearch.database.DatabaseManager;
import com.textsearch.models.DocumentRecord;

import java.sql.*;
import java.util.*;

/**
 * Persists and restores the InvertedIndex ({@code terms} and {@code postings} tables) in SQLite,
 * and verifies index consistency against stored documents.
 */
public class IndexRepository {
    private final DatabaseManager db;

    public IndexRepository(DatabaseManager db) {
        this.db = db;
    }

    public void saveFullIndex(InvertedIndex index) throws SQLException {
        db.executeInTransaction(conn -> {
            try (Statement st = conn.createStatement()) {
                st.execute("DELETE FROM postings");
                st.execute("DELETE FROM terms");
            }

            List<String> allTerms = index.getAllTerms();
            Map<String, Long> termIds = new HashMap<>(allTerms.size() * 2);

            String insertTermSql = "INSERT INTO terms(term, document_frequency, total_frequency) VALUES(?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(insertTermSql, Statement.RETURN_GENERATED_KEYS)) {
                for (String term : allTerms) {
                    PostingLinkedList list = index.getPostingList(term);
                    if (list == null || list.isEmpty()) {
                        continue;
                    }
                    ps.setString(1, term);
                    ps.setInt(2, list.size());
                    ps.setLong(3, list.getTotalFrequency());
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (keys.next()) {
                            termIds.put(term, keys.getLong(1));
                        }
                    }
                }
            }

            String insertPostingSql = "INSERT INTO postings(term_id, document_id, frequency, positions) VALUES(?, ?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(insertPostingSql)) {
                int batchCount = 0;
                for (String term : allTerms) {
                    Long termId = termIds.get(term);
                    if (termId == null) {
                        continue;
                    }
                    PostingLinkedList list = index.getPostingList(term);
                    for (PostingLinkedList.PostingNode node = list.getHead(); node != null; node = node.getNext()) {
                        ps.setLong(1, termId);
                        ps.setLong(2, node.getDocumentId());
                        ps.setInt(3, node.getFrequency());
                        ps.setString(4, encodePositions(node.getPositions()));
                        ps.addBatch();
                        batchCount++;
                        if (batchCount % 500 == 0) {
                            ps.executeBatch();
                        }
                    }
                }
                ps.executeBatch();
            }

            try (Statement st = conn.createStatement()) {
                st.execute("UPDATE documents SET indexed_at = CURRENT_TIMESTAMP");
            }
            return null;
        });
    }

    public boolean loadPersistedIndex(InvertedIndex targetIndex, List<DocumentRecord> documents) throws SQLException {
        return db.execute(conn -> {
            targetIndex.clear();
            if (documents.isEmpty()) {
                return true;
            }

            Map<Long, DocumentRecord> docMap = new HashMap<>(documents.size() * 2);
            for (DocumentRecord d : documents) {
                docMap.put(d.id(), d);
            }

            int persistedDocCount = 0;
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT COUNT(DISTINCT document_id) FROM postings")) {
                if (rs.next()) {
                    persistedDocCount = rs.getInt(1);
                }
            }

            // If postings table is empty or doesn't cover non-empty documents, signal caller to rebuild
            long nonEmptyDocs = documents.stream().filter(d -> d.body() != null && !d.body().isBlank()).count();
            if (nonEmptyDocs > 0 && persistedDocCount == 0) {
                return false;
            }

            String sql = """
                    SELECT t.term, p.document_id, p.frequency, p.positions
                    FROM postings p
                    JOIN terms t ON t.id = p.term_id
                    ORDER BY p.document_id
                    """;
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery(sql)) {
                while (rs.next()) {
                    String term = rs.getString(1);
                    long docId = rs.getLong(2);
                    int freq = rs.getInt(3);
                    String posStr = rs.getString(4);
                    DocumentRecord doc = docMap.get(docId);
                    if (doc != null) {
                        targetIndex.loadPosting(doc, term, freq, decodePositions(posStr));
                    }
                }
            }
            return targetIndex.getDocumentCount() >= nonEmptyDocs;
        });
    }

    public ValidationReport validateConsistency() throws SQLException {
        return db.execute(conn -> {
            int docCount = 0;
            int unindexedDocs = 0;
            int orphanedPostings = 0;
            int orphanedTerms = 0;
            int mismatchedDf = 0;

            try (Statement st = conn.createStatement()) {
                try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM documents")) {
                    if (rs.next()) docCount = rs.getInt(1);
                }
                try (ResultSet rs = st.executeQuery(
                        "SELECT COUNT(*) FROM documents WHERE indexed_at IS NULL OR id NOT IN (SELECT DISTINCT document_id FROM postings)")) {
                    if (rs.next()) unindexedDocs = rs.getInt(1);
                }
                try (ResultSet rs = st.executeQuery(
                        "SELECT COUNT(*) FROM postings WHERE document_id NOT IN (SELECT id FROM documents) OR term_id NOT IN (SELECT id FROM terms)")) {
                    if (rs.next()) orphanedPostings = rs.getInt(1);
                }
                try (ResultSet rs = st.executeQuery(
                        "SELECT COUNT(*) FROM terms WHERE id NOT IN (SELECT DISTINCT term_id FROM postings)")) {
                    if (rs.next()) orphanedTerms = rs.getInt(1);
                }
                try (ResultSet rs = st.executeQuery("""
                        SELECT COUNT(*) FROM terms t
                        WHERE t.document_frequency != (SELECT COUNT(*) FROM postings p WHERE p.term_id = t.id)
                        """)) {
                    if (rs.next()) mismatchedDf = rs.getInt(1);
                }
            }
            boolean healthy = unindexedDocs == 0 && orphanedPostings == 0 && orphanedTerms == 0 && mismatchedDf == 0;
            return new ValidationReport(docCount, unindexedDocs, orphanedPostings, orphanedTerms, mismatchedDf, healthy);
        });
    }

    public record ValidationReport(
            int totalDocuments,
            int unindexedDocuments,
            int orphanedPostings,
            int orphanedTerms,
            int mismatchedDocumentFrequencies,
            boolean healthy
    ) {
        public String summary() {
            if (healthy) {
                return "Healthy: All " + totalDocuments + " documents, terms, and postings are consistent.";
            }
            return String.format(
                    "Inconsistencies found — Unindexed docs: %d, Orphaned postings: %d, Orphaned terms: %d, Mismatched DF: %d",
                    unindexedDocuments, orphanedPostings, orphanedTerms, mismatchedDocumentFrequencies);
        }
    }

    private static String encodePositions(List<Integer> positions) {
        if (positions == null || positions.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(positions.size() * 4);
        for (int i = 0; i < positions.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(positions.get(i));
        }
        return sb.toString();
    }

    private static List<Integer> decodePositions(String encoded) {
        if (encoded == null || encoded.isBlank()) {
            return List.of();
        }
        String[] parts = encoded.split(",");
        List<Integer> list = new ArrayList<>(parts.length);
        for (String p : parts) {
            if (!p.isBlank()) {
                list.add(Integer.parseInt(p.trim()));
            }
        }
        return list;
    }
}
