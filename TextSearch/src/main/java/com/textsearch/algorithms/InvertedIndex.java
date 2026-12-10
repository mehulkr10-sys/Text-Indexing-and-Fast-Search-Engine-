package com.textsearch.algorithms;

import com.textsearch.models.DocumentRecord;
import com.textsearch.models.PostingEntry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

/**
 * Inverted Index mapping normalized terms to {@link PostingLinkedList} structures,
 * storing per-document frequencies and token positions, and backed by {@link CustomHashMap}.
 *
 * <p>Supports incremental indexing, document removal without full rebuild, and full index reconstruction.
 *
 * <p>Time Complexity:
 * - addDocument(D tokens): O(D * P_avg) where P_avg is average posting list length (or O(D) when docId is largest)
 * - removeDocument(docId): O(V * P_avg) across vocabulary V (or O(T_doc * P_avg) when tracking doc terms)
 * - term lookup: O(1) average via CustomHashMap
 *
 * <p>Space Complexity: O(N_docs + sum of all token occurrences)
 */
public class InvertedIndex {
    private final CustomHashMap<String, PostingLinkedList> index = new CustomHashMap<>(256);
    private final CustomHashMap<Long, DocumentRecord> documents = new CustomHashMap<>(64);
    private final CustomHashMap<Long, Integer> docTokenCounts = new CustomHashMap<>(64);
    private final CustomHashMap<Long, List<String>> docUniqueTerms = new CustomHashMap<>(64);

    private long totalTokenCount = 0;
    private long totalPostingsCount = 0;
    private long lastBuildTimeMs = 0;

    public synchronized void clear() {
        index.clear();
        documents.clear();
        docTokenCounts.clear();
        docUniqueTerms.clear();
        totalTokenCount = 0;
        totalPostingsCount = 0;
    }

    public synchronized void rebuild(List<DocumentRecord> allDocs, Function<String, List<String>> tokenizer) {
        long startNs = System.nanoTime();
        clear();
        for (DocumentRecord doc : allDocs) {
            addDocumentInternal(doc, tokenizer.apply(doc.body()));
        }
        lastBuildTimeMs = Math.max(1, (System.nanoTime() - startNs) / 1_000_000L);
    }

    public synchronized void addDocument(DocumentRecord doc, List<String> tokens) {
        if (documents.containsKey(doc.id())) {
            removeDocument(doc.id());
        }
        addDocumentInternal(doc, tokens);
    }

    private void addDocumentInternal(DocumentRecord doc, List<String> tokens) {
        documents.put(doc.id(), doc);
        docTokenCounts.put(doc.id(), tokens.size());
        totalTokenCount += tokens.size();

        CustomHashSet<String> uniqueInDoc = new CustomHashSet<>();
        for (int pos = 0; pos < tokens.size(); pos++) {
            String term = tokens.get(pos);
            PostingLinkedList list = index.get(term);
            if (list == null) {
                list = new PostingLinkedList();
                index.put(term, list);
            }
            int prevSize = list.size();
            list.addOccurrence(doc.id(), pos);
            if (list.size() > prevSize) {
                totalPostingsCount++;
            }
            uniqueInDoc.add(term);
        }
        docUniqueTerms.put(doc.id(), uniqueInDoc.toList());
    }

    /**
     * Loads a precomputed posting entry directly (e.g. when restoring persisted index data from SQLite).
     */
    public synchronized void loadPosting(DocumentRecord doc, String term, int frequency, List<Integer> positions) {
        if (!documents.containsKey(doc.id())) {
            documents.put(doc.id(), doc);
        }
        PostingLinkedList list = index.get(term);
        if (list == null) {
            list = new PostingLinkedList();
            index.put(term, list);
        }
        int prevSize = list.size();
        list.insertPosting(doc.id(), frequency, positions);
        if (list.size() > prevSize) {
            totalPostingsCount++;
        }
        List<String> terms = docUniqueTerms.get(doc.id());
        if (terms == null) {
            terms = new ArrayList<>();
            docUniqueTerms.put(doc.id(), terms);
        }
        if (!terms.contains(term)) {
            terms.add(term);
        }
        totalTokenCount += frequency;
        docTokenCounts.put(doc.id(), docTokenCounts.getOrDefault(doc.id(), 0) + frequency);
    }

    public synchronized boolean removeDocument(long documentId) {
        DocumentRecord existing = documents.remove(documentId);
        if (existing == null) {
            return false;
        }
        Integer tokenCount = docTokenCounts.remove(documentId);
        if (tokenCount != null) {
            totalTokenCount = Math.max(0, totalTokenCount - tokenCount);
        }
        List<String> terms = docUniqueTerms.remove(documentId);
        if (terms != null) {
            for (String term : terms) {
                PostingLinkedList list = index.get(term);
                if (list != null && list.removeDocument(documentId)) {
                    totalPostingsCount = Math.max(0, totalPostingsCount - 1);
                    if (list.isEmpty()) {
                        index.remove(term);
                    }
                }
            }
        }
        return true;
    }

    public synchronized PostingLinkedList getPostingList(String term) {
        return index.get(term);
    }

    public synchronized List<PostingEntry> getPostings(String term) {
        PostingLinkedList list = index.get(term);
        return list == null ? Collections.emptyList() : list.toList();
    }

    public synchronized CustomHashSet<Long> getDocumentIdSet(String term) {
        CustomHashSet<Long> ids = new CustomHashSet<>();
        PostingLinkedList list = index.get(term);
        if (list != null) {
            for (PostingLinkedList.PostingNode cur = list.getHead(); cur != null; cur = cur.getNext()) {
                ids.add(cur.getDocumentId());
            }
        }
        return ids;
    }

    public synchronized CustomHashSet<Long> getAllDocumentIdSet() {
        CustomHashSet<Long> ids = new CustomHashSet<>(Math.max(16, documents.size() * 2));
        for (Long id : documents.keys()) {
            ids.add(id);
        }
        return ids;
    }

    public synchronized DocumentRecord getDocument(long id) {
        return documents.get(id);
    }

    public synchronized List<DocumentRecord> getAllDocuments() {
        return documents.values();
    }

    public synchronized List<String> getAllTerms() {
        return index.keys();
    }

    public synchronized int getDocumentCount() {
        return documents.size();
    }

    public synchronized int getUniqueTermCount() {
        return index.size();
    }

    public synchronized long getTotalTokenCount() {
        return totalTokenCount;
    }

    public synchronized long getTotalPostingsCount() {
        return totalPostingsCount;
    }

    public synchronized long getLastBuildTimeMs() {
        return lastBuildTimeMs;
    }

    public synchronized void setLastBuildTimeMs(long lastBuildTimeMs) {
        this.lastBuildTimeMs = lastBuildTimeMs;
    }

    public synchronized int getDocumentTokenCount(long documentId) {
        return docTokenCounts.getOrDefault(documentId, 0);
    }

    public synchronized long estimateMemoryBytes() {
        long bytes = 0;
        for (DocumentRecord d : documents.values()) {
            bytes += 128L + (d.body() == null ? 0 : d.body().length() * 2L);
        }
        for (CustomHashMap.Entry<String, PostingLinkedList> entry : index.entries()) {
            bytes += 64L + entry.getKey().length() * 2L;
            PostingLinkedList list = entry.getValue();
            bytes += list.size() * 64L + list.getTotalFrequency() * 4L;
        }
        return bytes;
    }
}
