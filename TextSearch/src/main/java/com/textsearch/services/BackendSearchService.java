package com.textsearch.services;

import com.textsearch.engine.BackendSearchEngine;
import com.textsearch.models.SearchHistoryEntry;
import com.textsearch.models.SearchQueryOptions;
import com.textsearch.models.SearchResponse;
import com.textsearch.repositories.SearchHistoryRepository;
import com.textsearch.utils.AppLogger;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Coordinates search execution, autocomplete suggestions, search history persistence,
 * and search analytics metrics.
 */
public class BackendSearchService {
    private final BackendSearchEngine engine;
    private final SearchHistoryRepository historyRepo;
    private static final Map<String, String> RELATED_TERMS = Map.ofEntries(
            Map.entry("memory management", "virtual memory paging"),
            Map.entry("virtual memory", "address translation"),
            Map.entry("machine learning", "model training"),
            Map.entry("hash table", "hash map"),
            Map.entry("hash map", "hash table"),
            Map.entry("full text search", "inverted index"),
            Map.entry("optical character recognition", "ocr"),
            Map.entry("retrieval augmented generation", "rag"));

    public BackendSearchService(BackendSearchEngine engine, SearchHistoryRepository historyRepo) {
        this.engine = engine;
        this.historyRepo = historyRepo;
    }

    public SearchResponse executeSearch(SearchQueryOptions options, boolean recordInHistory) {
        SearchResponse response = engine.search(options);
        if (recordInHistory && options.query() != null && !options.query().isBlank() && response.errorMessage() == null) {
            try {
                List<String> keywords = engine.getPreprocessor().process(options.query());
                historyRepo.recordSearch(
                        options.query().trim(),
                        options.mode().getDisplayName(),
                        response.totalMatches(),
                        response.executionTimeMs(),
                        keywords
                );
            } catch (SQLException ex) {
                AppLogger.error(BackendSearchService.class, "Failed to record search history", ex);
            }
        }
        return response;
    }

    public List<String> getAutocompleteSuggestions(String queryText, int limit) {
        Set<String> merged = new LinkedHashSet<>();
        if (queryText != null) {
            String related = RELATED_TERMS.get(queryText.strip().toLowerCase(java.util.Locale.ROOT));
            if (related != null) merged.add(related);
        }
        // Trie prefix suggestions for current word
        merged.addAll(engine.autocomplete(queryText, limit));
        // History suggestions matching prefix
        try {
            if (queryText != null && !queryText.isBlank()) {
                merged.addAll(historyRepo.findRecentUniqueQueries(queryText.trim(), 5));
            } else {
                merged.addAll(historyRepo.findTopKeywords(limit).keySet());
            }
        } catch (SQLException ignored) {
        }
        List<String> out = new ArrayList<>(merged);
        return out.size() > limit ? out.subList(0, limit) : out;
    }

    public List<SearchHistoryEntry> getHistory(String queryFilter, String modeFilter, int limit) throws SQLException {
        return historyRepo.findAll(queryFilter, modeFilter, limit);
    }

    public Map<String, Integer> getTopKeywords(int limit) throws SQLException {
        return historyRepo.findTopKeywords(limit);
    }

    public Map<String, Integer> getDailySearchCounts(int daysLimit) throws SQLException {
        return historyRepo.findDailySearchCounts(daysLimit);
    }

    public int getTotalSearches() throws SQLException {
        return historyRepo.countTotalSearches();
    }

    public double getAverageExecutionTimeMs() throws SQLException {
        return historyRepo.averageExecutionTimeMs();
    }

    public void deleteHistoryEntry(long id) throws SQLException {
        historyRepo.deleteById(id);
    }

    public void clearHistory() throws SQLException {
        historyRepo.clearAll();
    }
}
