package com.textsearch.models;

/**
 * Persistent search history entry.
 */
public record SearchHistoryEntry(
        long id,
        String query,
        String mode,
        int resultCount,
        double executionTimeMs,
        String createdAt
) {
}
