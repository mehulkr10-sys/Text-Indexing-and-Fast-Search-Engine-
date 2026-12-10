package com.textsearch.algorithms;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Rabin-Karp exact string matching algorithm using a polynomial rolling hash with modular arithmetic
 * and explicit character-by-character verification to handle hash collisions.
 *
 * <p>Time Complexity:
 * - Average / Expected: O(n + m)
 * - Worst-case (all windows collide): O(n * m)
 *
 * <p>Space Complexity: O(1) auxiliary (plus O(k) for k returned match positions)
 */
public final class RabinKarpMatcher {
    private static final long BASE = 257L;
    private static final long MOD = 1_000_000_007L;

    private RabinKarpMatcher() {
    }

    public static List<Integer> findAll(String text, String pattern, boolean caseInsensitive) {
        if (text == null || pattern == null || pattern.isEmpty() || text.length() < pattern.length()) {
            return Collections.emptyList();
        }
        String t = caseInsensitive ? text.toLowerCase(Locale.ROOT) : text;
        String p = caseInsensitive ? pattern.toLowerCase(Locale.ROOT) : pattern;

        int n = t.length();
        int m = p.length();

        long highPow = 1L;
        for (int i = 0; i < m - 1; i++) {
            highPow = (highPow * BASE) % MOD;
        }

        long patternHash = 0L;
        long windowHash = 0L;
        for (int i = 0; i < m; i++) {
            patternHash = (patternHash * BASE + p.charAt(i)) % MOD;
            windowHash = (windowHash * BASE + t.charAt(i)) % MOD;
        }

        List<Integer> matches = new ArrayList<>();
        for (int i = 0; i <= n - m; i++) {
            if (patternHash == windowHash && exactMatchAt(t, p, i)) {
                matches.add(i);
            }
            if (i < n - m) {
                long removed = (t.charAt(i) * highPow) % MOD;
                windowHash = (windowHash - removed + MOD) % MOD;
                windowHash = (windowHash * BASE + t.charAt(i + m)) % MOD;
            }
        }
        return matches;
    }

    public static List<Integer> findAll(String text, String pattern) {
        return findAll(text, pattern, true);
    }

    public static boolean contains(String text, String pattern, boolean caseInsensitive) {
        if (text == null || pattern == null || pattern.isEmpty() || text.length() < pattern.length()) {
            return false;
        }
        String t = caseInsensitive ? text.toLowerCase(Locale.ROOT) : text;
        String p = caseInsensitive ? pattern.toLowerCase(Locale.ROOT) : pattern;

        int n = t.length();
        int m = p.length();
        long highPow = 1L;
        for (int i = 0; i < m - 1; i++) {
            highPow = (highPow * BASE) % MOD;
        }

        long patternHash = 0L;
        long windowHash = 0L;
        for (int i = 0; i < m; i++) {
            patternHash = (patternHash * BASE + p.charAt(i)) % MOD;
            windowHash = (windowHash * BASE + t.charAt(i)) % MOD;
        }

        for (int i = 0; i <= n - m; i++) {
            if (patternHash == windowHash && exactMatchAt(t, p, i)) {
                return true;
            }
            if (i < n - m) {
                long removed = (t.charAt(i) * highPow) % MOD;
                windowHash = (windowHash - removed + MOD) % MOD;
                windowHash = (windowHash * BASE + t.charAt(i + m)) % MOD;
            }
        }
        return false;
    }

    private static boolean exactMatchAt(String text, String pattern, int offset) {
        for (int j = 0; j < pattern.length(); j++) {
            if (text.charAt(offset + j) != pattern.charAt(j)) {
                return false;
            }
        }
        return true;
    }
}
