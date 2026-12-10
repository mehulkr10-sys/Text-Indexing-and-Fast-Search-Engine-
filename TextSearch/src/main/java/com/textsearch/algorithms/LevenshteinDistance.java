package com.textsearch.algorithms;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Levenshtein Edit Distance algorithm using Dynamic Programming for fuzzy search
 * and spelling correction suggestions.
 *
 * <p>Operations counted: character insertion, deletion, and substitution (each cost = 1).
 *
 * <p>Time Complexity:
 * - distance(a, b): O(|a| * |b|)
 * - findClosestTerms(query, V): O(|V| * |query| * avgLen) with length-difference pruning
 *
 * <p>Space Complexity: O(min(|a|, |b|)) using 1D rolling DP rows
 */
public final class LevenshteinDistance {
    public record FuzzyMatch(String term, int distance) {
    }

    private LevenshteinDistance() {
    }

    public static int compute(String a, String b) {
        if (a == null || b == null) {
            return a == null && b == null ? 0 : (a == null ? b.length() : a.length());
        }
        if (a.equals(b)) {
            return 0;
        }
        // Ensure 'shorter' is the inner dimension to minimize memory footprint
        String s1 = a.length() <= b.length() ? a : b;
        String s2 = a.length() <= b.length() ? b : a;

        int m = s1.length();
        int n = s2.length();
        if (m == 0) {
            return n;
        }

        int[] prev = new int[m + 1];
        int[] curr = new int[m + 1];
        for (int i = 0; i <= m; i++) {
            prev[i] = i;
        }

        for (int j = 1; j <= n; j++) {
            curr[0] = j;
            char c2 = s2.charAt(j - 1);
            for (int i = 1; i <= m; i++) {
                int cost = (s1.charAt(i - 1) == c2) ? 0 : 1;
                int deleteCost = prev[i] + 1;
                int insertCost = curr[i - 1] + 1;
                int substituteCost = prev[i - 1] + cost;
                curr[i] = Math.min(Math.min(deleteCost, insertCost), substituteCost);
            }
            int[] tmp = prev;
            prev = curr;
            curr = tmp;
        }
        return prev[m];
    }

    /**
     * Finds terms in {@code vocabulary} within {@code maxDistance} edits of {@code query},
     * sorted by ascending edit distance and then lexicographically.
     */
    public static List<FuzzyMatch> findClosestMatches(String query, Collection<String> vocabulary,
                                                      int maxDistance, int limit) {
        if (query == null || query.isEmpty() || vocabulary == null || vocabulary.isEmpty()) {
            return List.of();
        }
        List<FuzzyMatch> matches = new ArrayList<>();
        int qLen = query.length();
        for (String term : vocabulary) {
            if (Math.abs(term.length() - qLen) > maxDistance) {
                continue;
            }
            int dist = compute(query, term);
            if (dist <= maxDistance) {
                matches.add(new FuzzyMatch(term, dist));
            }
        }
        MergeSort.sort(matches, (x, y) -> {
            int cmp = Integer.compare(x.distance(), y.distance());
            return cmp != 0 ? cmp : x.term().compareTo(y.term());
        });
        if (limit > 0 && matches.size() > limit) {
            return new ArrayList<>(matches.subList(0, limit));
        }
        return matches;
    }
}
