package com.textsearch.services;

import com.textsearch.algorithms.*;
import com.textsearch.engine.BackendSearchEngine;
import com.textsearch.engine.SyntheticDatasetGenerator;
import com.textsearch.engine.TextPreprocessor;
import com.textsearch.models.BenchmarkResult;
import com.textsearch.models.DocumentRecord;

import java.util.*;
import java.util.function.IntSupplier;

/**
 * Executes genuine warm-up + multi-iteration benchmarks comparing equivalent algorithms:
 * 1. Single-token document retrieval: Linear Scan vs Inverted Index
 * 2. Exact substring/phrase matching: KMP vs Rabin-Karp vs Naive Sliding Window
 * 3. Prefix lookup: Trie Prefix Search vs Linear Vocabulary Scan
 * 4. Result sorting: Merge Sort vs Quick Sort
 */
public class BackendBenchmarkService {
    public record SuiteReport(
            int documentCount,
            int uniqueTerms,
            long indexBuildTimeMs,
            long estimatedMemoryBytes,
            List<BenchmarkResult> results
    ) {
    }

    private final BackendSearchEngine activeEngine;

    public BackendBenchmarkService(BackendSearchEngine activeEngine) {
        this.activeEngine = activeEngine;
    }

    public SuiteReport runSuite(String keyword, String phrase, int syntheticDocCount) {
        BackendSearchEngine benchEngine;
        long buildMs;
        if (syntheticDocCount > 0) {
            List<DocumentRecord> syntheticDocs = SyntheticDatasetGenerator.generate(syntheticDocCount, 42L);
            benchEngine = new BackendSearchEngine(new TextPreprocessor(
                    activeEngine.getPreprocessor().isRemoveStopWords(),
                    activeEngine.getPreprocessor().isEnableStemming()
            ));
            long t0 = System.nanoTime();
            benchEngine.rebuild(syntheticDocs);
            buildMs = Math.max(1, (System.nanoTime() - t0) / 1_000_000L);
        } else {
            benchEngine = activeEngine;
            buildMs = activeEngine.getIndex().getLastBuildTimeMs();
        }

        List<DocumentRecord> docs = benchEngine.getIndex().getAllDocuments();
        int docCount = docs.size();
        int uniqueTerms = benchEngine.getIndex().getUniqueTermCount();
        long memBytes = benchEngine.getIndex().estimateMemoryBytes();

        String cleanKeyword = (keyword == null || keyword.isBlank()) ? "java" : keyword.trim();
        List<String> kwTokens = benchEngine.getPreprocessor().process(cleanKeyword);
        String indexedTerm = kwTokens.isEmpty() ? TextPreprocessor.normalizeText(cleanKeyword) : kwTokens.get(0);
        String cleanPhrase = (phrase == null || phrase.isBlank()) ? "binary search tree" : phrase.trim();
        String normPhrase = TextPreprocessor.normalizeForPhrase(cleanPhrase);
        String prefix = indexedTerm.length() >= 3 ? indexedTerm.substring(0, 3) : indexedTerm;

        int warmup = 10;
        int iterations = docCount > 1500 ? 30 : 80;

        List<BenchmarkResult> results = new ArrayList<>();

        // 1. Single-token retrieval: Linear vs Inverted Index
        results.add(measure(
                "Single-Token Lookup",
                "Linear Search",
                "Scans and tokenizes every document body sequentially to find matching documents.",
                "O(N * L)", "O(L)",
                docCount, Math.min(warmup, 3), Math.min(iterations, 15),
                () -> benchEngine.linearSearchCount(cleanKeyword)
        ));
        results.add(measure(
                "Single-Token Lookup",
                "Inverted Index (HashMap + LinkedList)",
                "O(1) HashMap lookup retrieving the term's PostingLinkedList directly.",
                "O(1) avg", "O(V + P)",
                docCount, warmup, iterations,
                () -> {
                    PostingLinkedList pl = benchEngine.getIndex().getPostingList(indexedTerm);
                    return pl == null ? 0 : pl.size();
                }
        ));

        // 2. Exact phrase matching: KMP vs Rabin-Karp vs Naive
        List<String> normalizedBodies = new ArrayList<>(docCount);
        for (DocumentRecord d : docs) {
            normalizedBodies.add(TextPreprocessor.normalizeForPhrase(d.body()));
        }

        results.add(measure(
                "Exact Phrase Matching",
                "KMP Algorithm (LPS Array)",
                "Precomputes LPS array to guarantee linear-time substring matching with zero backtracking.",
                "O(N * (L + M))", "O(M)",
                docCount, warmup, iterations,
                () -> {
                    int count = 0;
                    for (String body : normalizedBodies) {
                        count += KMPMatcher.findAll(body, normPhrase, false).size();
                    }
                    return count;
                }
        ));
        results.add(measure(
                "Exact Phrase Matching",
                "Rabin-Karp (Rolling Hash)",
                "Computes polynomial rolling hashes over text windows and verifies exact characters on hash match.",
                "O(N * (L + M)) avg", "O(1)",
                docCount, warmup, iterations,
                () -> {
                    int count = 0;
                    for (String body : normalizedBodies) {
                        count += RabinKarpMatcher.findAll(body, normPhrase, false).size();
                    }
                    return count;
                }
        ));

        results.add(measure("Exact Phrase Matching", "Naive Sliding Window",
                "Compares each character in the pattern at every possible offset.", "O(N * L * M)", "O(1)",
                docCount, Math.min(warmup, 3), Math.min(iterations, 15), () -> {
                    int count = 0;
                    for (String body : normalizedBodies) {
                        for (int offset = 0; offset <= body.length() - normPhrase.length(); offset++) {
                            if (body.regionMatches(offset, normPhrase, 0, normPhrase.length())) count++;
                        }
                    }
                    return count;
                }));

        // 3. Prefix search: Trie vs Linear Vocabulary Scan
        List<String> vocab = benchEngine.getIndex().getAllTerms();
        results.add(measure(
                "Prefix Lookup",
                "Linear Vocabulary Scan",
                "Checks every unique term in the vocabulary list with startsWith().",
                "O(V * P)", "O(1)",
                vocab.size(), warmup, iterations,
                () -> {
                    int c = 0;
                    for (String term : vocab) {
                        if (term.startsWith(prefix)) c++;
                    }
                    return c;
                }
        ));
        results.add(measure(
                "Prefix Lookup",
                "Trie Prefix Tree",
                "Traverses prefix characters directly and collects only the matching subtree.",
                "O(P + K)", "O(Sigma * V)",
                vocab.size(), warmup, iterations,
                () -> benchEngine.getTrie().findAllWithPrefix(prefix).size()
        ));

        // 4. Sorting equivalent sets of records: Merge Sort vs Quick Sort
        int sortSampleSize = Math.max(200, Math.min(2000, Math.max(docCount * 10, vocab.size())));
        List<Double> sampleScores = new ArrayList<>(sortSampleSize);
        Random rnd = new Random(123);
        for (int i = 0; i < sortSampleSize; i++) {
            sampleScores.add(rnd.nextDouble() * 1000.0);
        }
        Comparator<Double> descCmp = Comparator.reverseOrder();

        results.add(measure(
                "Result Ranking Sort",
                "Merge Sort",
                "Stable divide-and-conquer sort guaranteeing O(n log n) worst-case performance.",
                "O(n log n)", "O(n)",
                sortSampleSize, warmup, iterations,
                () -> {
                    List<Double> copy = new ArrayList<>(sampleScores);
                    MergeSort.sort(copy, descCmp);
                    return copy.size();
                }
        ));
        results.add(measure(
                "Result Ranking Sort",
                "Quick Sort (Median-of-Three)",
                "In-place partitioning sort with median-of-three pivot and insertion cutoff.",
                "O(n log n) avg", "O(log n)",
                sortSampleSize, warmup, iterations,
                () -> {
                    List<Double> copy = new ArrayList<>(sampleScores);
                    QuickSort.sort(copy, descCmp);
                    return copy.size();
                }
        ));

        return new SuiteReport(docCount, uniqueTerms, buildMs, memBytes, results);
    }

    private BenchmarkResult measure(String category,
                                    String algorithmName,
                                    String purpose,
                                    String timeComplexity,
                                    String spaceComplexity,
                                    int itemCount,
                                    int warmupIterations,
                                    int measuredIterations,
                                    IntSupplier task) {
        int lastMatch = 0;
        for (int i = 0; i < warmupIterations; i++) {
            lastMatch = task.getAsInt();
        }
        double minUs = Double.MAX_VALUE;
        double maxUs = 0.0;
        long totalNs = 0L;

        for (int i = 0; i < measuredIterations; i++) {
            long s = System.nanoTime();
            lastMatch = task.getAsInt();
            long e = System.nanoTime();
            long delta = e - s;
            totalNs += delta;
            double us = delta / 1_000.0;
            if (us < minUs) minUs = us;
            if (us > maxUs) maxUs = us;
        }
        if (measuredIterations == 0) {
            minUs = 0.0;
        }
        double avgUs = measuredIterations == 0 ? 0.0 : (totalNs / 1_000.0) / measuredIterations;
        double totalMs = totalNs / 1_000_000.0;
        return new BenchmarkResult(
                category, algorithmName, purpose, timeComplexity, spaceComplexity,
                itemCount, lastMatch, warmupIterations, measuredIterations,
                avgUs, minUs, maxUs, totalMs
        );
    }
}
