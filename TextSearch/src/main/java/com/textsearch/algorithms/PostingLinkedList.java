package com.textsearch.algorithms;

import com.textsearch.models.PostingEntry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Custom singly Linked List representing the posting list of a single indexed term.
 * Nodes are maintained in ascending order of documentId for deterministic traversal and fast merging.
 *
 * <p>Time Complexity:
 * - insertOrAddPosition / delete / find: O(P) where P is the posting list length (number of docs containing term)
 * - traversal (toList): O(P)
 *
 * <p>Space Complexity: O(P + total positions stored)
 */
public class PostingLinkedList {
    public static final class PostingNode {
        final long documentId;
        int frequency;
        final List<Integer> positions;
        PostingNode next;

        PostingNode(long documentId, int frequency, List<Integer> positions, PostingNode next) {
            this.documentId = documentId;
            this.frequency = frequency;
            this.positions = positions;
            this.next = next;
        }

        public long getDocumentId() {
            return documentId;
        }

        public int getFrequency() {
            return frequency;
        }

        public List<Integer> getPositions() {
            return Collections.unmodifiableList(positions);
        }

        public PostingNode getNext() {
            return next;
        }
    }

    private PostingNode head;
    private int size;
    private long totalFrequency;

    public void addOccurrence(long documentId, int position) {
        if (head == null || documentId < head.documentId) {
            List<Integer> pos = new ArrayList<>();
            pos.add(position);
            head = new PostingNode(documentId, 1, pos, head);
            size++;
            totalFrequency++;
            return;
        }

        PostingNode prev = null;
        PostingNode cur = head;
        while (cur != null && cur.documentId < documentId) {
            prev = cur;
            cur = cur.next;
        }

        if (cur != null && cur.documentId == documentId) {
            cur.frequency++;
            cur.positions.add(position);
            totalFrequency++;
        } else {
            List<Integer> pos = new ArrayList<>();
            pos.add(position);
            PostingNode node = new PostingNode(documentId, 1, pos, cur);
            if (prev == null) {
                head = node;
            } else {
                prev.next = node;
            }
            size++;
            totalFrequency++;
        }
    }

    public void insertPosting(long documentId, int frequency, List<Integer> positions) {
        List<Integer> posCopy = new ArrayList<>(positions);
        if (head == null || documentId < head.documentId) {
            head = new PostingNode(documentId, frequency, posCopy, head);
            size++;
            totalFrequency += frequency;
            return;
        }
        PostingNode prev = null;
        PostingNode cur = head;
        while (cur != null && cur.documentId < documentId) {
            prev = cur;
            cur = cur.next;
        }
        if (cur != null && cur.documentId == documentId) {
            totalFrequency -= cur.frequency;
            cur.frequency = frequency;
            cur.positions.clear();
            cur.positions.addAll(posCopy);
            totalFrequency += frequency;
        } else {
            PostingNode node = new PostingNode(documentId, frequency, posCopy, cur);
            if (prev == null) {
                head = node;
            } else {
                prev.next = node;
            }
            size++;
            totalFrequency += frequency;
        }
    }

    public boolean removeDocument(long documentId) {
        PostingNode prev = null;
        PostingNode cur = head;
        while (cur != null && cur.documentId <= documentId) {
            if (cur.documentId == documentId) {
                if (prev == null) {
                    head = cur.next;
                } else {
                    prev.next = cur.next;
                }
                size--;
                totalFrequency -= cur.frequency;
                return true;
            }
            prev = cur;
            cur = cur.next;
        }
        return false;
    }

    public PostingNode find(long documentId) {
        PostingNode cur = head;
        while (cur != null && cur.documentId <= documentId) {
            if (cur.documentId == documentId) {
                return cur;
            }
            cur = cur.next;
        }
        return null;
    }

    public PostingNode getHead() {
        return head;
    }

    public int size() {
        return size;
    }

    public long getTotalFrequency() {
        return totalFrequency;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public List<PostingEntry> toList() {
        List<PostingEntry> list = new ArrayList<>(size);
        for (PostingNode cur = head; cur != null; cur = cur.next) {
            list.add(new PostingEntry(cur.documentId, cur.frequency, List.copyOf(cur.positions)));
        }
        return list;
    }
}
