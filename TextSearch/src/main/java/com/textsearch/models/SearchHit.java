package com.textsearch.models;

import java.util.List;

/**
 * Represents a matched document with relevance score, occurrence counts, snippet, and match spans.
 */
public record SearchHit(
        DocumentRecord document,
        double score,
        int totalOccurrences,
        String snippet,
        List<String> matchedTerms
) {
}
