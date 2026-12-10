package com.textsearch.algorithms;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Knuth-Morris-Pratt (KMP) exact string matching algorithm using the Longest Proper Prefix-Suffix (LPS) array.
 * Avoids backtracking in the input text when a mismatch occurs.
 *
 * <p>Time Complexity: O(n + m) where n = text.length(), m = pattern.length()
 * <p>Space Complexity: O(m) for the LPS failure function array
 */
public final class KMPMatcher {
    private KMPMatcher() {
    }

    /**
     * Builds the Longest Proper Prefix which is also Suffix (LPS) array for the pattern.
     */
    public static int[] computeLpsArray(String pattern) {
        int m = pattern.length();
        int[] lps = new int[m];
        int len = 0;
        int i = 1;
        while (i < m) {
            if (pattern.charAt(i) == pattern.charAt(len)) {
                len++;
                lps[i] = len;
                i++;
            } else if (len != 0) {
                len = lps[len - 1];
            } else {
                lps[i] = 0;
                i++;
            }
        }
        return lps;
    }

    /**
     * Finds all starting indices where {@code pattern} occurs in {@code text}.
     */
    public static List<Integer> findAll(String text, String pattern, boolean caseInsensitive) {
        if (text == null || pattern == null || pattern.isEmpty() || text.length() < pattern.length()) {
            return Collections.emptyList();
        }
        String t = caseInsensitive ? text.toLowerCase(Locale.ROOT) : text;
        String p = caseInsensitive ? pattern.toLowerCase(Locale.ROOT) : pattern;

        int[] lps = computeLpsArray(p);
        List<Integer> matches = new ArrayList<>();
        int n = t.length();
        int m = p.length();
        int i = 0;
        int j = 0;

        while (i < n) {
            if (t.charAt(i) == p.charAt(j)) {
                i++;
                j++;
                if (j == m) {
                    matches.add(i - j);
                    j = lps[j - 1];
                }
            } else if (j != 0) {
                j = lps[j - 1];
            } else {
                i++;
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
        int[] lps = computeLpsArray(p);
        int i = 0;
        int j = 0;
        while (i < t.length()) {
            if (t.charAt(i) == p.charAt(j)) {
                i++;
                j++;
                if (j == p.length()) {
                    return true;
                }
            } else if (j != 0) {
                j = lps[j - 1];
            } else {
                i++;
            }
        }
        return false;
    }

    public static int countOccurrences(String text, String pattern, boolean caseInsensitive) {
        return findAll(text, pattern, caseInsensitive).size();
    }
}
