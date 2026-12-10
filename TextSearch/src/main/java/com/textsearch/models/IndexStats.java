package com.textsearch.models;

/**
 * Snapshot of inverted index health, sizes, and timings.
 */
public record IndexStats(
        int totalDocuments,
        long totalWords,
        int uniqueTerms,
        long totalPostings,
        long indexBuildTimeMs,
        String lastIndexedAt,
        long estimatedMemoryBytes,
        long sqliteDbBytes,
        boolean healthy,
        String healthMessage
) {
}
