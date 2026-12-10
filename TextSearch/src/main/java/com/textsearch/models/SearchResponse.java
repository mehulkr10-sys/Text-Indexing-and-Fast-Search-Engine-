package com.textsearch.models;

import java.util.List;

/**
 * Full response returned by a search query execution, including pagination and suggestions.
 */
public record SearchResponse(
        List<SearchHit> pageHits,
        List<SearchHit> allHits,
        int totalMatches,
        int totalOccurrences,
        int currentPage,
        int totalPages,
        double executionTimeMs,
        List<String> spellingSuggestions,
        String errorMessage
) {
}
