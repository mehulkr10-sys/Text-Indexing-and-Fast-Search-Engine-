package com.textsearch.services;

import com.textsearch.engine.BackendSearchEngine;
import com.textsearch.models.DocumentRecord;
import com.textsearch.repositories.AnalyticsRepository;
import com.textsearch.repositories.DocumentRepository;
import com.textsearch.repositories.IndexRepository;
import com.textsearch.utils.AppLogger;

import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.*;
import java.util.stream.Stream;

/**
 * Manages document import (single, multi, folder), SHA-256 duplicate detection,
 * metadata updates, deletion, reindexing, and opening original files.
 */
public class BackendDocumentService {
    public static final String SAMPLE_CATEGORY = "Sample Documents";

    public record ImportReport(
            int importedCount,
            int duplicateCount,
            int failedCount,
            List<String> duplicateNames,
            List<String> errors
    ) {
    }

    private final DocumentRepository documentRepo;
    private final IndexRepository indexRepo;
    private final AnalyticsRepository analyticsRepo;
    private final BackendSearchEngine engine;

    public BackendDocumentService(DocumentRepository documentRepo,
                           IndexRepository indexRepo,
                           AnalyticsRepository analyticsRepo,
                           BackendSearchEngine engine) {
        this.documentRepo = documentRepo;
        this.indexRepo = indexRepo;
        this.analyticsRepo = analyticsRepo;
        this.engine = engine;
    }

    public synchronized ImportReport importPaths(List<Path> paths, boolean autoIndex) {
        List<Path> filesToProcess = expandPaths(paths);
        int imported = 0;
        int duplicates = 0;
        List<String> dupNames = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        long startNs = System.nanoTime();

        for (Path path : filesToProcess) {
            try {
                DocumentExtractor.ExtractedDocument extracted = DocumentExtractor.extract(path);
                Optional<DocumentRecord> existingByHash = documentRepo.findBySha256(extracted.sha256());
                if (existingByHash.isPresent()
                        && !Objects.equals(existingByHash.get().filePath(), extracted.filePath())) {
                    duplicates++;
                    documentRepo.recordDuplicate(existingByHash.get().id(), extracted.filePath(), extracted.sha256(), extracted.fileSize());
                    dupNames.add(extracted.fileName() + " (matches " + existingByHash.get().name() + ")");
                    continue;
                }

                int wordCount = engine.getPreprocessor().rawTokens(extracted.body()).size();
                String category = inferCategory(path, extracted.fileName());
                if ("General".equals(category)) category=TopicClassifier.classify(extracted.fileName(),extracted.body());
                List<String> tags = List.of(extracted.fileType().toLowerCase(Locale.ROOT), category.toLowerCase(Locale.ROOT));
                var existingId = documentRepo.idAtPath(extracted.filePath());
                var previous = existingId.isPresent() ? documentRepo.findById(existingId.get()) : Optional.<DocumentRecord>empty();
                if (previous.isPresent()) {
                    category = previous.get().category();
                    tags = previous.get().tags();
                }

                DocumentRecord toSave = new DocumentRecord(
                        0,
                        previous.map(DocumentRecord::name).orElse(extracted.fileName()),
                        extracted.filePath(),
                        extracted.fileType(),
                        extracted.fileSize(),
                        extracted.sha256(),
                        wordCount,
                        category,
                        tags,
                        extracted.body(),
                        null,
                        null,
                        null
                );
                DocumentRecord saved = documentRepo.upsert(toSave);
                if (autoIndex) {
                    engine.indexDocument(saved);
                    documentRepo.markIndexed(saved.id());
                }
                imported++;
            } catch (Exception ex) {
                AppLogger.warn(BackendDocumentService.class, "Failed importing " + path + ": " + ex.getMessage());
                errors.add(path.getFileName() + ": " + ex.getMessage());
            }
        }

        if (imported > 0 && autoIndex) {
            try {
                indexRepo.saveFullIndex(engine.getIndex());
                double ms = (System.nanoTime() - startNs) / 1_000_000.0;
                analyticsRepo.logIndexingOperation("IMPORT_BATCH", imported,
                        engine.getIndex().getUniqueTermCount(), ms, "SUCCESS",
                        "Imported " + imported + " document(s), skipped " + duplicates + " duplicate(s)");
            } catch (SQLException ex) {
                AppLogger.error(BackendDocumentService.class, "Failed persisting index after import", ex);
                errors.add("Index persistence warning: " + ex.getMessage());
            }
        }

        return new ImportReport(imported, duplicates, errors.size(), dupNames, errors);
    }

    private List<Path> expandPaths(List<Path> inputs) {
        List<Path> files = new ArrayList<>();
        Set<Path> seen = new HashSet<>();
        for (Path p : inputs) {
            if (p == null || !Files.exists(p)) {
                continue;
            }
            if (Files.isDirectory(p)) {
                try (Stream<Path> walk = Files.walk(p)) {
                    walk.filter(Files::isRegularFile)
                            .filter(DocumentExtractor::isSupportedFile)
                            .forEach(f -> {
                                Path norm = f.toAbsolutePath().normalize();
                                if (seen.add(norm)) {
                                    files.add(norm);
                                }
                            });
                } catch (IOException ex) {
                    AppLogger.warn(BackendDocumentService.class, "Folder scan failed for " + p + ": " + ex.getMessage());
                }
            } else if (Files.isRegularFile(p)) {
                Path norm = p.toAbsolutePath().normalize();
                if (seen.add(norm)) {
                    files.add(norm);
                }
            }
        }
        return files;
    }

    private String inferCategory(Path path, String fileName) {
        Path norm = path.toAbsolutePath().normalize();
        if (norm.toString().toLowerCase(Locale.ROOT).contains("sample_documents")) {
            return SAMPLE_CATEGORY;
        }
        String lower = fileName.toLowerCase(Locale.ROOT);
        if (lower.contains("java") || lower.contains("python") || lower.contains("cpp") || lower.contains("c_")) {
            return "Programming";
        }
        if (lower.contains("algo") || lower.contains("tree") || lower.contains("sort")
                || lower.contains("graph") || lower.contains("heap") || lower.contains("trie")
                || lower.contains("data_struct") || lower.contains("hash")) {
            return "Algorithms & DSA";
        }
        if (lower.contains("os") || lower.contains("operating") || lower.contains("network")
                || lower.contains("dbms") || lower.contains("sql") || lower.contains("cloud")
                || lower.contains("security")) {
            return "Systems & CS";
        }
        Path parent = path.getParent();
        if (parent != null && "sample_documents".equalsIgnoreCase(parent.getFileName().toString())) {
            return "Sample Corpus";
        }
        return "General";
    }

    public List<DocumentRecord> getAllDocuments() throws SQLException {
        return documentRepo.findAll();
    }

    public List<String> duplicateLocations() throws SQLException { return documentRepo.duplicateLocations(); }

    public synchronized void correctExtractedText(long id, String body) throws SQLException {
        if (body.isBlank()) throw new IllegalArgumentException("The corrected text is empty.");
        var corrected = documentRepo.correctText(id, body, engine.getPreprocessor().rawTokens(body).size());
        engine.indexDocument(corrected);
        documentRepo.markIndexed(id);
        indexRepo.saveFullIndex(engine.getIndex());
    }

    public List<DocumentRecord> getRecentDocuments(int limit) throws SQLException {
        return documentRepo.findRecent(limit);
    }

    public Map<String, Integer> getDocumentTypeDistribution() throws SQLException {
        return documentRepo.countByFileType();
    }

    public void renameDocument(long id, String newName) throws SQLException {
        if (newName == null || newName.isBlank()) {
            throw new IllegalArgumentException("Document name cannot be empty.");
        }
        documentRepo.rename(id, newName.trim());
        Optional<DocumentRecord> updated = documentRepo.findById(id);
        updated.ifPresent(engine::indexDocument);
    }

    public void updateDocumentMetadata(long id, String category, List<String> tags) throws SQLException {
        documentRepo.updateMetadata(id, category, tags);
        Optional<DocumentRecord> updated = documentRepo.findById(id);
        updated.ifPresent(engine::indexDocument);
    }

    public void deleteDocument(long id) throws SQLException {
        long startNs = System.nanoTime();
        documentRepo.deleteById(id);
        engine.removeDocument(id);
        double ms = (System.nanoTime() - startNs) / 1_000_000.0;
        analyticsRepo.logIndexingOperation("DELETE_DOC", 1, engine.getIndex().getUniqueTermCount(),
                ms, "SUCCESS", "Removed document ID " + id + " and pruned postings");
    }

    public synchronized void removeMissingPath(Path path) throws SQLException {
        if (Files.notExists(path)) {
            var id = documentRepo.idAtPath(path.toString());
            if (id.isPresent()) deleteDocument(id.get());
        }
    }

    public int deleteDocuments(Collection<Long> ids) throws SQLException {
        long startNs = System.nanoTime();
        int deleted = documentRepo.deleteByIds(ids);
        for (Long id : ids) {
            engine.removeDocument(id);
        }
        double ms = (System.nanoTime() - startNs) / 1_000_000.0;
        analyticsRepo.logIndexingOperation("BULK_DELETE", deleted, engine.getIndex().getUniqueTermCount(),
                ms, "SUCCESS", "Bulk deleted " + deleted + " document(s)");
        return deleted;
    }

    public int removeSampleDocuments() throws SQLException {
        long startNs = System.nanoTime();
        List<Long> deletedIds = documentRepo.deleteByCategory(SAMPLE_CATEGORY);
        for (Long id : deletedIds) {
            engine.removeDocument(id);
        }
        double ms = (System.nanoTime() - startNs) / 1_000_000.0;
        analyticsRepo.logIndexingOperation("REMOVE_SAMPLES", deletedIds.size(), engine.getIndex().getUniqueTermCount(),
                ms, "SUCCESS", "Removed " + deletedIds.size() + " sample document(s); user documents preserved");
        return deletedIds.size();
    }

    public void reindexDocument(long id) throws SQLException {
        long startNs = System.nanoTime();
        Optional<DocumentRecord> opt = documentRepo.findById(id);
        if (opt.isEmpty()) {
            throw new IllegalArgumentException("Document not found: " + id);
        }
        DocumentRecord doc = opt.get();
        engine.indexDocument(doc);
        documentRepo.markIndexed(id);
        indexRepo.saveFullIndex(engine.getIndex());
        double ms = (System.nanoTime() - startNs) / 1_000_000.0;
        analyticsRepo.logIndexingOperation("REINDEX_DOC", 1, engine.getIndex().getUniqueTermCount(),
                ms, "SUCCESS", "Reindexed " + doc.name());
    }

    public void openOriginalDocument(DocumentRecord doc) throws IOException {
        if (doc == null || doc.filePath() == null || doc.filePath().isBlank()) {
            throw new IOException("No original file path stored for this document.");
        }
        Path path = Path.of(doc.filePath());
        if (!Files.exists(path)) {
            throw new IOException("Original file is missing on disk: " + path);
        }
        if (!Desktop.isDesktopSupported()) {
            throw new IOException("Desktop file opening is not supported in this environment.");
        }
        Desktop.getDesktop().open(path.toFile());
    }
}
