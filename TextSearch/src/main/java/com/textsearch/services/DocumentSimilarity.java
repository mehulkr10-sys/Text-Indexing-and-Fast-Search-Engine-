package com.textsearch.services;

import com.textsearch.engine.TextPreprocessor;
import com.textsearch.models.DocumentRecord;
import java.util.*;

public final class DocumentSimilarity {
    public record Match(DocumentRecord first, DocumentRecord second, double jaccard) {}
    private final TextPreprocessor parser = new TextPreprocessor(false, false);

    public List<Match> find(List<DocumentRecord> documents, double threshold) {
        if (!(threshold > 0 && threshold <= 1)) throw new IllegalArgumentException("Threshold must be in (0, 1].");
        var matches = new ArrayList<Match>();
        Map<String, List<Integer>> postings = new HashMap<>();
        int[] sizes = new int[documents.size()];
        for (int i = 0; i < documents.size(); i++) {
            Set<String> words = new HashSet<>(parser.rawTokens(documents.get(i).body()));
            sizes[i] = words.size();
            Map<Integer, Integer> overlaps = new HashMap<>();
            for (String word : words) {
                var previous = postings.computeIfAbsent(word, k -> new ArrayList<>());
                for (int j : previous) {
                    if (Math.min(sizes[i], sizes[j]) >= threshold * Math.max(sizes[i], sizes[j]))
                        overlaps.merge(j, 1, Integer::sum);
                }
                previous.add(i);
            }
            for (var pair : overlaps.entrySet()) {
                int j = pair.getKey();
                double score = (double) pair.getValue() / ((long) sizes[i] + sizes[j] - pair.getValue());
                if (score >= threshold) matches.add(new Match(documents.get(j), documents.get(i), score));
            }
        }
        matches.sort(Comparator.comparingDouble(Match::jaccard).reversed());
        return matches;
    }
}
