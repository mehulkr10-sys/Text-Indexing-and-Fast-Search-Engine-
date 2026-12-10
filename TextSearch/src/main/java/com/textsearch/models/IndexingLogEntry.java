package com.textsearch.models;

/**
 * Audit log entry for indexing and index maintenance operations.
 */
public record IndexingLogEntry(
        long id,
        String action,
        int documentCount,
        int termCount,
        double durationMs,
        String status,
        String details,
        String createdAt
) {
}
