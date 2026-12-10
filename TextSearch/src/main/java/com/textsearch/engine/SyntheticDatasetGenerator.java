package com.textsearch.engine;

import com.textsearch.models.DocumentRecord;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Generates varied synthetic educational documents in memory for scaling benchmarks
 * (e.g., 100, 500, 1,000, and 5,000 documents) without modifying the user's persistent database.
 */
public final class SyntheticDatasetGenerator {
    private static final String[] TOPICS = {
            "Data Structures", "Java Programming", "Operating Systems", "Computer Networks",
            "Database Management", "Algorithms", "Artificial Intelligence", "Cybersecurity",
            "Cloud Computing", "Software Engineering", "Python", "C++ Programming"
    };

    private static final String[] SENTENCES = {
            "An inverted index maps unique keywords to posting linked lists storing document frequencies and token positions.",
            "Binary search trees and balanced AVL trees provide logarithmic lookup time for ordered keys.",
            "Knuth-Morris-Pratt uses the LPS prefix array to achieve linear-time exact phrase matching without backtracking.",
            "Rabin-Karp computes rolling hashes over sliding windows and verifies exact characters on hash collision.",
            "Merge sort guarantees O(n log n) time complexity with stable ordering for search result ranking.",
            "Quick sort uses in-place partitioning around a median-of-three pivot for cache-friendly sorting.",
            "A min-heap priority queue efficiently extracts the top K highest scoring documents in O(N log K) time.",
            "TF-IDF combines log-scaled term frequency with inverse document frequency to score document relevance.",
            "Operating system kernels coordinate process scheduling, virtual memory paging, deadlocks, and file systems.",
            "TCP/IP networking relies on packet routing, congestion control, DNS resolution, and TLS encryption.",
            "Relational database engines enforce ACID transactions, B-tree indexes, foreign key constraints, and SQL normalization.",
            "Levenshtein edit distance measures character insertions, deletions, and substitutions for fuzzy spelling correction.",
            "Tries support fast prefix autocomplete and wildcard pattern traversal across large vocabularies.",
            "Microservices architectures leverage containers, distributed caching, load balancing, and observability pipelines."
    };

    private SyntheticDatasetGenerator() {
    }

    public static List<DocumentRecord> generate(int count, long seed) {
        Random random = new Random(seed);
        List<DocumentRecord> docs = new ArrayList<>(count);
        for (int i = 1; i <= count; i++) {
            String topic = TOPICS[i % TOPICS.length];
            StringBuilder body = new StringBuilder(512);
            body.append("Document ").append(i).append(" - ").append(topic).append(" Technical Note.\n");
            int sentenceCount = 5 + random.nextInt(5);
            for (int s = 0; s < sentenceCount; s++) {
                body.append(SENTENCES[random.nextInt(SENTENCES.length)]).append(' ');
            }
            if (i % 4 == 0) {
                body.append("Java search engine optimization with binary search tree and hash map indexing. ");
            }
            if (i % 7 == 0) {
                body.append("SQLite persistence uses prepared statements and transactional integrity checks. ");
            }
            String text = body.toString().trim();
            docs.add(new DocumentRecord(
                    i,
                    String.format("synthetic_%s_%04d.txt", topic.toLowerCase().replace(" ", "_"), i),
                    null,
                    "TXT",
                    text.length(),
                    null,
                    text.split("\\s+").length,
                    topic,
                    List.of("synthetic", topic.toLowerCase()),
                    text,
                    null,
                    "2026-12-10 00:00:00",
                    "2026-12-10 00:00:00"
            ));
        }
        return docs;
    }
}
