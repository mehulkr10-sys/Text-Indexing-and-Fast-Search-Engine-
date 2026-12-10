package com.textsearch.algorithms;

import com.textsearch.models.DocumentRecord;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class AlgorithmsTest {

    @Test
    void customHashMapHandlesResizeAndCollisions() {
        CustomHashMap<String, Integer> map = new CustomHashMap<>(4);
        for (int i = 0; i < 200; i++) {
            map.put("key_" + i, i * 10);
        }
        assertEquals(200, map.size());
        assertEquals(1450, map.get("key_145"));
        assertTrue(map.containsKey("key_0"));
        assertEquals(100, map.remove("key_10"));
        assertFalse(map.containsKey("key_10"));
        assertEquals(199, map.size());
    }

    @Test
    void customHashSetSupportsBooleanOperations() {
        CustomHashSet<Long> a = new CustomHashSet<>(List.of(1L, 2L, 3L));
        CustomHashSet<Long> b = new CustomHashSet<>(List.of(2L, 3L, 4L));

        CustomHashSet<Long> union = CustomHashSet.union(a, b);
        assertEquals(Set.of(1L, 2L, 3L, 4L), new HashSet<>(union.toList()));

        CustomHashSet<Long> inter = CustomHashSet.intersection(a, b);
        assertEquals(Set.of(2L, 3L), new HashSet<>(inter.toList()));

        CustomHashSet<Long> diff = CustomHashSet.difference(a, b);
        assertEquals(Set.of(1L), new HashSet<>(diff.toList()));
    }

    @Test
    void postingLinkedListMaintainsSortedOrderAndDeletesCleanly() {
        PostingLinkedList list = new PostingLinkedList();
        list.addOccurrence(10L, 4);
        list.addOccurrence(2L, 0);
        list.addOccurrence(10L, 12);
        list.addOccurrence(5L, 7);

        assertEquals(3, list.size());
        assertEquals(4, list.getTotalFrequency());

        var entries = list.toList();
        assertEquals(2L, entries.get(0).documentId());
        assertEquals(5L, entries.get(1).documentId());
        assertEquals(10L, entries.get(2).documentId());
        assertEquals(List.of(4, 12), entries.get(2).positions());

        assertTrue(list.removeDocument(5L));
        assertFalse(list.removeDocument(999L));
        assertEquals(2, list.size());
        assertEquals(3, list.getTotalFrequency());
    }

    @Test
    void invertedIndexTracksPositionsAndSupportsIncrementalUpdates() {
        InvertedIndex index = new InvertedIndex();
        DocumentRecord d1 = new DocumentRecord(1L, "a.txt", "java tree java");
        DocumentRecord d2 = new DocumentRecord(2L, "b.txt", "python tree");

        index.addDocument(d1, List.of("java", "tree", "java"));
        index.addDocument(d2, List.of("python", "tree"));

        assertEquals(2, index.getDocumentCount());
        assertEquals(3, index.getUniqueTermCount());

        PostingLinkedList javaList = index.getPostingList("java");
        assertNotNull(javaList);
        assertEquals(1, javaList.size());
        assertEquals(List.of(0, 2), javaList.find(1L).getPositions());

        assertTrue(index.removeDocument(1L));
        assertNull(index.getPostingList("java"));
        assertEquals(1, index.getPostingList("tree").size());
        assertEquals(1, index.getDocumentCount());
    }

    @Test
    void trieSupportsPrefixSuggestionsAndWildcards() {
        Trie trie = new Trie();
        trie.insert("search", 5);
        trie.insert("searching", 2);
        trie.insert("server", 8);
        trie.insert("sort", 3);
        trie.insert("tree", 4);

        assertTrue(trie.contains("search"));
        assertFalse(trie.contains("sear"));
        assertTrue(trie.startsWith("sear"));

        List<String> suggestions = trie.suggest("se", 5);
        assertEquals("server", suggestions.get(0)); // highest weight
        assertTrue(suggestions.contains("search"));
        assertTrue(suggestions.contains("searching"));

        List<String> wildcardStar = trie.matchWildcard("s*t", 10);
        assertEquals(List.of("sort"), wildcardStar);

        List<String> wildcardQ = trie.matchWildcard("t?ee", 10);
        assertEquals(List.of("tree"), wildcardQ);
    }

    @Test
    void kmpAndRabinKarpFindExactAndOverlappingMatches() {
        String text = "ababaabaababa";
        String pattern = "ababa";

        assertArrayEquals(new int[]{0, 0, 1, 2, 3}, KMPMatcher.computeLpsArray("ababa"));

        List<Integer> kmpMatches = KMPMatcher.findAll(text, pattern, false);
        List<Integer> rkMatches = RabinKarpMatcher.findAll(text, pattern, false);

        assertEquals(List.of(0, 8), kmpMatches);
        assertEquals(kmpMatches, rkMatches);
        assertTrue(KMPMatcher.contains("Binary Search Tree", "search tree", true));
        assertTrue(RabinKarpMatcher.contains("Binary Search Tree", "search tree", true));
        assertFalse(RabinKarpMatcher.contains("Binary Tree", "search tree", true));
    }

    @Test
    void levenshteinDistanceComputesEditsAndSuggestions() {
        assertEquals(0, LevenshteinDistance.compute("java", "java"));
        assertEquals(1, LevenshteinDistance.compute("search", "serch"));
        assertEquals(3, LevenshteinDistance.compute("kitten", "sitting"));

        List<LevenshteinDistance.FuzzyMatch> matches = LevenshteinDistance.findClosestMatches(
                "algoritm", List.of("algorithm", "logarithm", "python", "binary"), 2, 5);
        assertFalse(matches.isEmpty());
        assertEquals("algorithm", matches.get(0).term());
        assertEquals(1, matches.get(0).distance());
    }

    @Test
    void mergeSortQuickSortAndMinHeapWorkCorrectly() {
        List<Integer> data = new ArrayList<>(List.of(42, 7, 19, 3, 99, 12, 7, 55, 1, 28));
        List<Integer> expected = new ArrayList<>(data);
        Collections.sort(expected);

        List<Integer> mergeInput = new ArrayList<>(data);
        MergeSort.sort(mergeInput, Integer::compareTo);
        assertEquals(expected, mergeInput);

        List<Integer> quickInput = new ArrayList<>(data);
        QuickSort.sort(quickInput, Integer::compareTo);
        assertEquals(expected, quickInput);

        List<Integer> top3 = MinHeap.topK(data, 3, Integer::compareTo);
        assertEquals(List.of(99, 55, 42), top3);
    }

    @Test
    void booleanEvaluatorHonorsParenthesesAndOperatorPrecedence() {
        InvertedIndex index = new InvertedIndex();
        index.addDocument(new DocumentRecord(1L, "d1.txt", ""), List.of("java", "search"));
        index.addDocument(new DocumentRecord(2L, "d2.txt", ""), List.of("python", "search"));
        index.addDocument(new DocumentRecord(3L, "d3.txt", ""), List.of("java", "legacy"));
        index.addDocument(new DocumentRecord(4L, "d4.txt", ""), List.of("c", "systems"));

        // Precedence: NOT > AND > OR
        // (java OR python) AND NOT legacy -> docs 1 and 2
        List<String> terms = new ArrayList<>();
        CustomHashSet<Long> res = BooleanExpressionEvaluator.evaluate(
                "(java OR python) AND NOT legacy", index, List::of, terms);
        assertEquals(Set.of(1L, 2L), new HashSet<>(res.toList()));

        // Without parens: c OR java AND search -> c OR (java AND search) -> docs 1 and 4
        CustomHashSet<Long> prec = BooleanExpressionEvaluator.evaluate(
                "c OR java AND search", index, List::of, new ArrayList<>());
        assertEquals(Set.of(1L, 4L), new HashSet<>(prec.toList()));

        assertThrows(IllegalArgumentException.class, () ->
                BooleanExpressionEvaluator.evaluate("(java AND python", index, List::of, new ArrayList<>()));
    }

    @Test
    void tfIdfRanksMoreRelevantDocumentHigher() {
        InvertedIndex index = new InvertedIndex();
        index.addDocument(new DocumentRecord(1L, "focused.txt", ""), List.of("java", "java", "java", "code"));
        index.addDocument(new DocumentRecord(2L, "sparse.txt", ""), List.of("java", "a", "b", "c", "d", "e", "f", "g"));
        index.addDocument(new DocumentRecord(3L, "other.txt", ""), List.of("python", "code"));

        double s1 = TfIdfCalculator.scoreDocument(1L, List.of("java"), index);
        double s2 = TfIdfCalculator.scoreDocument(2L, List.of("java"), index);
        double s3 = TfIdfCalculator.scoreDocument(3L, List.of("java"), index);

        assertTrue(s1 > s2);
        assertTrue(s2 > s3);
        assertEquals(0.0, s3);
    }
}
