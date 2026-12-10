package com.textsearch.algorithms;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Trie (Prefix Tree) for fast prefix lookup, autocomplete suggestions, and wildcard matching.
 *
 * <p>Time Complexity:
 * - insert(word): O(L) where L is word length (plus TreeMap branch factor O(log Sigma))
 * - search / startsWith: O(L)
 * - suggest(prefix, k): O(L + M) where M is number of nodes visited in the prefix subtree
 *
 * <p>Space Complexity: O(total characters across distinct indexed words)
 */
public class Trie {
    private static final class TrieNode {
        final TreeMap<Character, TrieNode> children = new TreeMap<>();
        boolean isWordEnd = false;
        int frequency = 0;
    }

    private final TrieNode root = new TrieNode();
    private int wordCount = 0;

    public synchronized void clear() {
        root.children.clear();
        wordCount = 0;
    }

    public synchronized void insert(String word) {
        insert(word, 1);
    }

    public synchronized void insert(String word, int weight) {
        if (word == null || word.isEmpty()) {
            return;
        }
        TrieNode current = root;
        for (int i = 0; i < word.length(); i++) {
            char ch = word.charAt(i);
            current = current.children.computeIfAbsent(ch, c -> new TrieNode());
        }
        if (!current.isWordEnd) {
            current.isWordEnd = true;
            wordCount++;
        }
        current.frequency += Math.max(1, weight);
    }

    public synchronized boolean contains(String word) {
        TrieNode node = findNode(word);
        return node != null && node.isWordEnd;
    }

    public synchronized boolean startsWith(String prefix) {
        return findNode(prefix) != null;
    }

    private TrieNode findNode(String prefix) {
        if (prefix == null || prefix.isEmpty()) {
            return root;
        }
        TrieNode current = root;
        for (int i = 0; i < prefix.length(); i++) {
            current = current.children.get(prefix.charAt(i));
            if (current == null) {
                return null;
            }
        }
        return current;
    }

    private record WeightedTerm(String term, int frequency) {
    }

    /**
     * Returns up to {@code limit} terms starting with {@code prefix}, ranked by descending frequency
     * and lexicographical tie-breaking.
     */
    public synchronized List<String> suggest(String prefix, int limit) {
        if (prefix == null || limit <= 0) {
            return Collections.emptyList();
        }
        TrieNode startNode = findNode(prefix);
        if (startNode == null) {
            return Collections.emptyList();
        }
        List<WeightedTerm> collected = new ArrayList<>();
        collectAll(startNode, new StringBuilder(prefix), collected, Math.max(limit * 8, 128));
        MergeSort.sort(collected, (a, b) -> {
            int cmp = Integer.compare(b.frequency(), a.frequency());
            return cmp != 0 ? cmp : a.term().compareTo(b.term());
        });
        List<String> result = new ArrayList<>(Math.min(limit, collected.size()));
        for (int i = 0; i < Math.min(limit, collected.size()); i++) {
            result.add(collected.get(i).term());
        }
        return result;
    }

    /**
     * Returns all indexed terms matching a prefix.
     */
    public synchronized List<String> findAllWithPrefix(String prefix) {
        if (prefix == null) {
            return Collections.emptyList();
        }
        TrieNode startNode = findNode(prefix);
        if (startNode == null) {
            return Collections.emptyList();
        }
        List<WeightedTerm> collected = new ArrayList<>();
        collectAll(startNode, new StringBuilder(prefix), collected, Integer.MAX_VALUE);
        List<String> out = new ArrayList<>(collected.size());
        for (WeightedTerm wt : collected) {
            out.add(wt.term());
        }
        return out;
    }

    /**
     * Matches wildcard patterns containing '*' (zero or more chars) and '?' (single char).
     */
    public synchronized List<String> matchWildcard(String pattern, int limit) {
        if (pattern == null || pattern.isEmpty() || limit <= 0) {
            return Collections.emptyList();
        }
        List<String> results = new ArrayList<>();
        CustomHashSet<String> seen = new CustomHashSet<>();
        matchWildcardDfs(root, pattern, 0, new StringBuilder(), results, seen, limit);
        return results;
    }

    private void matchWildcardDfs(TrieNode node, String pattern, int pIdx, StringBuilder current,
                                  List<String> results, CustomHashSet<String> seen, int limit) {
        if (results.size() >= limit) {
            return;
        }
        if (pIdx == pattern.length()) {
            if (node.isWordEnd) {
                String word = current.toString();
                if (!seen.contains(word)) {
                    seen.add(word);
                    results.add(word);
                }
            }
            return;
        }
        char p = pattern.charAt(pIdx);
        if (p == '*') {
            // Collapse consecutive '*' characters
            while (pIdx + 1 < pattern.length() && pattern.charAt(pIdx + 1) == '*') {
                pIdx++;
            }
            // Match zero characters
            matchWildcardDfs(node, pattern, pIdx + 1, current, results, seen, limit);
            // Match one or more characters
            for (Map.Entry<Character, TrieNode> entry : node.children.entrySet()) {
                current.append(entry.getKey());
                matchWildcardDfs(entry.getValue(), pattern, pIdx, current, results, seen, limit);
                current.deleteCharAt(current.length() - 1);
                if (results.size() >= limit) {
                    return;
                }
            }
        } else if (p == '?') {
            for (Map.Entry<Character, TrieNode> entry : node.children.entrySet()) {
                current.append(entry.getKey());
                matchWildcardDfs(entry.getValue(), pattern, pIdx + 1, current, results, seen, limit);
                current.deleteCharAt(current.length() - 1);
                if (results.size() >= limit) {
                    return;
                }
            }
        } else {
            TrieNode next = node.children.get(p);
            if (next != null) {
                current.append(p);
                matchWildcardDfs(next, pattern, pIdx + 1, current, results, seen, limit);
                current.deleteCharAt(current.length() - 1);
            }
        }
    }

    private void collectAll(TrieNode node, StringBuilder path, List<WeightedTerm> out, int cap) {
        if (out.size() >= cap) {
            return;
        }
        if (node.isWordEnd) {
            out.add(new WeightedTerm(path.toString(), node.frequency));
        }
        for (Map.Entry<Character, TrieNode> entry : node.children.entrySet()) {
            path.append(entry.getKey());
            collectAll(entry.getValue(), path, out, cap);
            path.deleteCharAt(path.length() - 1);
            if (out.size() >= cap) {
                return;
            }
        }
    }

    public synchronized int getWordCount() {
        return wordCount;
    }
}
