package com.textsearch.services;

import com.textsearch.algorithms.InvertedIndex;
import com.textsearch.algorithms.PostingLinkedList;
import com.textsearch.config.AppConfig;
import com.textsearch.models.SearchHistoryEntry;
import com.textsearch.models.SearchHit;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Exports search results, search history, and index vocabulary statistics to CSV files.
 */
public final class BackendExportService {
    private static final DateTimeFormatter FILE_TS = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private BackendExportService() {
    }

    public static Path exportSearchResults(String query, List<SearchHit> hits, Path targetFile) throws IOException {
        Path out = ensurePath(targetFile, "search_results_" + LocalDateTime.now().format(FILE_TS) + ".csv");
        try (BufferedWriter bw = Files.newBufferedWriter(out, StandardCharsets.UTF_8)) {
            bw.write("Rank,Document Name,File Type,Score,Occurrences,Word Count,Category,File Path,Snippet");
            bw.newLine();
            for (int i = 0; i < hits.size(); i++) {
                SearchHit h = hits.get(i);
                bw.write(String.join(",",
                        String.valueOf(i + 1),
                        csv(h.document().name()),
                        csv(h.document().displayType()),
                        String.format("%.4f", h.score()),
                        String.valueOf(h.totalOccurrences()),
                        String.valueOf(h.document().wordCount()),
                        csv(h.document().category()),
                        csv(h.document().filePath()),
                        csv(h.snippet())
                ));
                bw.newLine();
            }
        }
        return out;
    }

    public static Path exportSearchHistory(List<SearchHistoryEntry> entries, Path targetFile) throws IOException {
        Path out = ensurePath(targetFile, "search_history_" + LocalDateTime.now().format(FILE_TS) + ".csv");
        try (BufferedWriter bw = Files.newBufferedWriter(out, StandardCharsets.UTF_8)) {
            bw.write("ID,Timestamp,Mode,Query,Results,Execution Time (ms)");
            bw.newLine();
            for (SearchHistoryEntry e : entries) {
                bw.write(String.join(",",
                        String.valueOf(e.id()),
                        csv(e.createdAt()),
                        csv(e.mode()),
                        csv(e.query()),
                        String.valueOf(e.resultCount()),
                        String.format("%.3f", e.executionTimeMs())
                ));
                bw.newLine();
            }
        }
        return out;
    }

    public static Path exportIndexStats(InvertedIndex index, Path targetFile) throws IOException {
        Path out = ensurePath(targetFile, "index_stats_" + LocalDateTime.now().format(FILE_TS) + ".csv");
        List<String> terms = index.getAllTerms();
        com.textsearch.algorithms.MergeSort.sort(terms, String::compareTo);
        try (BufferedWriter bw = Files.newBufferedWriter(out, StandardCharsets.UTF_8)) {
            bw.write("Term,Document Frequency,Total Occurrences,Document IDs");
            bw.newLine();
            for (String term : terms) {
                PostingLinkedList pl = index.getPostingList(term);
                if (pl == null) continue;
                StringBuilder ids = new StringBuilder();
                for (PostingLinkedList.PostingNode n = pl.getHead(); n != null; n = n.getNext()) {
                    if (ids.length() > 0) ids.append(';');
                    ids.append(n.getDocumentId()).append('(').append(n.getFrequency()).append(')');
                }
                bw.write(String.join(",",
                        csv(term),
                        String.valueOf(pl.size()),
                        String.valueOf(pl.getTotalFrequency()),
                        csv(ids.toString())
                ));
                bw.newLine();
            }
        }
        return out;
    }

    private static Path ensurePath(Path targetFile, String defaultName) throws IOException {
        Path out = targetFile != null ? targetFile : AppConfig.EXPORTS_DIR.resolve(defaultName);
        if (out.getParent() != null) {
            Files.createDirectories(out.getParent());
        }
        return out;
    }

    private static String csv(String value) {
        if (value == null) {
            return "\"\"";
        }
        String escaped = value.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }
}
