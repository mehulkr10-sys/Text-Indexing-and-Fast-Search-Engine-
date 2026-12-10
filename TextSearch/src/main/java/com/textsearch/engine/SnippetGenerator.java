package com.textsearch.engine;

import com.textsearch.algorithms.KMPMatcher;

import java.util.List;
import java.util.Locale;

/**
 * Generates contextual preview snippets centered around matched query terms or phrases.
 */
public final class SnippetGenerator {
    private static final int DEFAULT_SNIPPET_RADIUS = 95;

    private SnippetGenerator() {
    }

    public static String createSnippet(String body, List<String> termsToFind) {
        if (body == null || body.isBlank()) {
            return "";
        }
        String collapsed = body.replaceAll("\\s+", " ").trim();
        if (collapsed.length() <= DEFAULT_SNIPPET_RADIUS * 2) {
            return collapsed;
        }

        int bestIdx = -1;
        if (termsToFind != null) {
            String lower = collapsed.toLowerCase(Locale.ROOT);
            for (String term : termsToFind) {
                if (term == null || term.isBlank()) {
                    continue;
                }
                List<Integer> matches = KMPMatcher.findAll(lower, term.toLowerCase(Locale.ROOT), false);
                if (!matches.isEmpty()) {
                    int idx = matches.get(0);
                    if (bestIdx == -1 || idx < bestIdx) {
                        bestIdx = idx;
                    }
                }
            }
        }

        if (bestIdx < 0) {
            return collapsed.substring(0, Math.min(collapsed.length(), DEFAULT_SNIPPET_RADIUS * 2)) + "...";
        }

        int start = Math.max(0, bestIdx - DEFAULT_SNIPPET_RADIUS);
        int end = Math.min(collapsed.length(), bestIdx + DEFAULT_SNIPPET_RADIUS);

        // Snap to word boundaries where convenient
        if (start > 0) {
            int spaceAfter = collapsed.indexOf(' ', start);
            if (spaceAfter > start && spaceAfter - start < 20) {
                start = spaceAfter + 1;
            }
        }
        if (end < collapsed.length()) {
            int spaceBefore = collapsed.lastIndexOf(' ', end);
            if (spaceBefore > start && end - spaceBefore < 20) {
                end = spaceBefore;
            }
        }

        StringBuilder sb = new StringBuilder();
        if (start > 0) {
            sb.append("...");
        }
        sb.append(collapsed, start, end);
        if (end < collapsed.length()) {
            sb.append("...");
        }
        return sb.toString();
    }
}
