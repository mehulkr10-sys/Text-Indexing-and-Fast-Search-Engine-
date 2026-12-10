package com.textsearch.models;

import java.util.List;

/**
 * Represents a stored and indexed document in the TextSearch system.
 */
public record DocumentRecord(
        long id,
        String name,
        String filePath,
        String fileType,
        long fileSize,
        String sha256,
        int wordCount,
        String category,
        List<String> tags,
        String body,
        String indexedAt,
        String createdAt,
        String updatedAt
) {
    public DocumentRecord(long id, String name, String body) {
        this(id, name, null, "TXT", body == null ? 0 : body.length(), null,
                body == null || body.isBlank() ? 0 : body.trim().split("\\s+").length,
                "General", List.of(), body == null ? "" : body, null, null, null);
    }

    public String displayType() {
        return fileType == null ? "UNKNOWN" : fileType.toUpperCase();
    }
}
