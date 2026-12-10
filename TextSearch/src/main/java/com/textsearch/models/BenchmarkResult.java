package com.textsearch.models;

/**
 * Real measured benchmark metrics for a single algorithm run.
 */
public record BenchmarkResult(
        String category,
        String algorithmName,
        String purposeDescription,
        String timeComplexity,
        String spaceComplexity,
        int documentsSearched,
        int matchesFound,
        int warmupIterations,
        int measuredIterations,
        double averageTimeUs,
        double minTimeUs,
        double maxTimeUs,
        double totalTimeMs
) {
}
