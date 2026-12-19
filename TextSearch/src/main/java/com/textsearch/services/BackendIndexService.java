package com.textsearch.services;

import com.textsearch.algorithms.InvertedIndex;
import com.textsearch.algorithms.PostingLinkedList;
import com.textsearch.database.DatabaseManager;
import com.textsearch.engine.BackendSearchEngine;
import com.textsearch.models.DocumentRecord;
import com.textsearch.models.IndexStats;
import com.textsearch.models.IndexingLogEntry;
import com.textsearch.models.PostingEntry;
import com.textsearch.repositories.AnalyticsRepository;
import com.textsearch.repositories.DocumentRepository;
import com.textsearch.repositories.IndexRepository;
import com.textsearch.utils.FormatUtils;

import java.sql.SQLException;
import java.util.List;

/**
 * Coordinates index initialization, full rebuilds, integrity verification, and recovery.
 */
public class BackendIndexService {
    private final DatabaseManager db;
    private final DocumentRepository documentRepo;
    private final IndexRepository indexRepo;
    private final AnalyticsRepository analyticsRepo;
    private final BackendSearchEngine engine;
    private volatile String lastIndexedTimestamp = "Never";

    public BackendIndexService(DatabaseManager db,
                        DocumentRepository documentRepo,
                        IndexRepository indexRepo,
                        AnalyticsRepository analyticsRepo,
                        BackendSearchEngine engine) {
        this.db = db;
        this.documentRepo = documentRepo;
        this.indexRepo = indexRepo;
        this.analyticsRepo = analyticsRepo;
        this.engine = engine;
    }

    public void initializeOnStartup() throws SQLException {
        long startNs = System.nanoTime();
        List<DocumentRecord> docs = documentRepo.findAll();
        boolean loaded = indexRepo.loadPersistedIndex(engine.getIndex(), docs);
        if (loaded) {
            engine.rebuildTrieFromIndex();
            long elapsedMs = Math.max(1, (System.nanoTime() - startNs) / 1_000_000L);
            engine.getIndex().setLastBuildTimeMs(elapsedMs);
            lastIndexedTimestamp = FormatUtils.nowTimestamp();
        } else {
            rebuildFullIndex();
        }
    }

    public void rebuildFullIndex() throws SQLException {
        long startNs = System.nanoTime();
        List<DocumentRecord> docs = documentRepo.findAll();
        engine.rebuild(docs);
        indexRepo.saveFullIndex(engine.getIndex());
        documentRepo.markAllIndexed();
        double ms = (System.nanoTime() - startNs) / 1_000_000.0;
        lastIndexedTimestamp = FormatUtils.nowTimestamp();
        analyticsRepo.logIndexingOperation("FULL_REBUILD", docs.size(),
                engine.getIndex().getUniqueTermCount(), ms, "SUCCESS",
                "Rebuilt inverted index, posting lists, and Trie");
    }

    public String validateIntegrity() throws SQLException {
        StringBuilder sb = new StringBuilder();
        boolean dbOk = db.checkIntegrity(sb);
        IndexRepository.ValidationReport report = indexRepo.validateConsistency();
        sb.append('\n').append(report.summary());
        int memDocs = engine.getIndex().getDocumentCount();
        int dbDocs = report.totalDocuments();
        if (memDocs != dbDocs) {
            sb.append(String.format("%nWarning: In-memory index has %d docs while SQLite has %d docs.", memDocs, dbDocs));
        } else {
            sb.append(String.format("%nIn-memory InvertedIndex synchronized (%d docs, %d terms).",
                    memDocs, engine.getIndex().getUniqueTermCount()));
        }
        if (!dbOk || !report.healthy() || memDocs != dbDocs) {
            return "ISSUES DETECTED:\n" + sb;
        }
        return sb.toString();
    }

    public void recoverIndex() throws SQLException {
        rebuildFullIndex();
    }

    public IndexStats getStats() throws SQLException {
        InvertedIndex idx = engine.getIndex();
        IndexRepository.ValidationReport validation = indexRepo.validateConsistency();
        boolean memAligned = idx.getDocumentCount() == validation.totalDocuments();
        boolean healthy = validation.healthy() && memAligned;
        String msg = healthy
                ? "Healthy (In-memory & SQLite synchronized)"
                : (memAligned ? validation.summary() : "In-memory index out of sync with SQLite; click Rebuild Index.");

        return new IndexStats(
                idx.getDocumentCount(),
                idx.getTotalTokenCount(),
                idx.getUniqueTermCount(),
                idx.getTotalPostingsCount(),
                idx.getLastBuildTimeMs(),
                lastIndexedTimestamp,
                idx.estimateMemoryBytes(),
                db.getDatabaseSizeBytes(),
                healthy,
                msg
        );
    }

    public List<String> getAllTermsSorted() {
        List<String> terms = engine.getIndex().getAllTerms();
        com.textsearch.algorithms.MergeSort.sort(terms, String::compareTo);
        return terms;
    }

    public List<PostingEntry> getPostingsForTerm(String term) {
        return engine.getIndex().getPostings(term);
    }

    public PostingLinkedList getPostingListForTerm(String term) {
        return engine.getIndex().getPostingList(term);
    }

    public List<IndexingLogEntry> getRecentLogs(int limit) throws SQLException {
        return analyticsRepo.findRecentLogs(limit);
    }
}
