package com.textsearch.models;

import java.util.List;

/**
 * Represents a single entry in a term's posting list: document ID, term frequency, and token positions.
 */
public record PostingEntry(long documentId, int frequency, List<Integer> positions) {
}
