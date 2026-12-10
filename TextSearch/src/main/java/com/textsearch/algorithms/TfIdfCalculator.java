package com.textsearch.algorithms;

import java.util.Collection;

/**
 * TF-IDF (Term Frequency - Inverse Document Frequency) relevance scoring engine.
 *
 * <p>Formulas:
 * - TF(t, d) = 1 + ln(freq(t, d)) if freq(t, d) > 0, else 0
 * - IDF(t, D) = ln(1 + N / (1 + df(t))) where N = total documents, df(t) = document frequency of term t
 * - Score(q, d) = sum_{t in unique(q)} TF(t, d) * IDF(t, D) * lengthNorm(d)
 *
 * <p>Time Complexity: O(|q|) per candidate document using O(1) posting lookup.
 * <p>Space Complexity: O(1)
 */
public final class TfIdfCalculator {
    private TfIdfCalculator() {
    }

    public static double computeTf(int termFrequencyInDoc) {
        if (termFrequencyInDoc <= 0) {
            return 0.0;
        }
        return 1.0 + Math.log(termFrequencyInDoc);
    }

    public static double computeIdf(int totalDocuments, int documentFrequency) {
        if (totalDocuments <= 0) {
            return 0.0;
        }
        return Math.log(1.0 + (double) totalDocuments / (1.0 + Math.max(0, documentFrequency)));
    }

    public static double scoreDocument(long documentId, Collection<String> queryTerms, InvertedIndex index) {
        int totalDocs = index.getDocumentCount();
        if (totalDocs == 0 || queryTerms == null || queryTerms.isEmpty()) {
            return 0.0;
        }
        double score = 0.0;
        CustomHashSet<String> seen = new CustomHashSet<>();
        for (String term : queryTerms) {
            if (term == null || term.isEmpty() || seen.contains(term)) {
                continue;
            }
            seen.add(term);
            PostingLinkedList postingList = index.getPostingList(term);
            if (postingList == null || postingList.isEmpty()) {
                continue;
            }
            PostingLinkedList.PostingNode node = postingList.find(documentId);
            if (node != null && node.getFrequency() > 0) {
                double tf = computeTf(node.getFrequency());
                double idf = computeIdf(totalDocs, postingList.size());
                score += tf * idf;
            }
        }
        int docTokens = Math.max(1, index.getDocumentTokenCount(documentId));
        // Gentle sublinear length normalization so short focused docs aren't drowned out by huge docs
        double norm = 1.0 / Math.sqrt(Math.max(1.0, Math.log10(10.0 + docTokens)));
        return score * norm;
    }
}
