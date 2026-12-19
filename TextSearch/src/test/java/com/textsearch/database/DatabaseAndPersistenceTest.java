package com.textsearch.database;

import com.textsearch.engine.BackendSearchEngine;
import com.textsearch.models.AppSettings;
import com.textsearch.models.DocumentRecord;
import com.textsearch.models.SearchMode;
import com.textsearch.repositories.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseAndPersistenceTest {

    @Test
    void initializesSchemaCascadesDeletesAndSupportsBackupRestore(@TempDir Path tempDir) throws Exception {
        Path dbPath = tempDir.resolve("test.db");
        Path backupPath = tempDir.resolve("backup.db");

        try (DatabaseManager db = new DatabaseManager(dbPath)) {
            DocumentRepository docRepo = new DocumentRepository(db);
            IndexRepository indexRepo = new IndexRepository(db);
            SearchHistoryRepository histRepo = new SearchHistoryRepository(db);
            SettingsRepository settingsRepo = new SettingsRepository(db);
            AnalyticsRepository analyticsRepo = new AnalyticsRepository(db);

            BackendSearchEngine engine = new BackendSearchEngine();
            DocumentRecord doc1 = docRepo.upsert(new DocumentRecord(0, "doc1.txt", "/tmp/doc1.txt", "TXT", 42,
                    "hash1", 5, "CS", List.of("java", "dsa"), "Java inverted index test", null, null, null));
            DocumentRecord doc2 = docRepo.upsert(new DocumentRecord(0, "doc2.txt", "/tmp/doc2.txt", "TXT", 30,
                    "hash2", 4, "CS", List.of("python"), "Python data science", null, null, null));

            engine.rebuild(List.of(doc1, doc2));
            indexRepo.saveFullIndex(engine.getIndex());
            assertTrue(indexRepo.validateConsistency().healthy());

            histRepo.recordSearch("java", "All Words", 1, 0.42, List.of("java"));
            assertEquals(1, histRepo.countTotalSearches());

            AppSettings customSettings = new AppSettings(false, SearchMode.BOOLEAN, 250, 16, true, true, true);
            settingsRepo.save(customSettings);
            assertEquals(customSettings, settingsRepo.load());

            analyticsRepo.logIndexingOperation("TEST", 2, engine.getIndex().getUniqueTermCount(), 1.2, "SUCCESS", "ok");
            assertEquals(1, analyticsRepo.findRecentLogs(5).size());

            // Backup before deleting doc1
            db.backupTo(backupPath);

            // Delete doc1 and verify no orphaned terms or postings remain
            assertTrue(docRepo.deleteById(doc1.id()));
            IndexRepository.ValidationReport reportAfterDelete = indexRepo.validateConsistency();
            assertTrue(reportAfterDelete.healthy(), reportAfterDelete.summary());
            assertEquals(1, docRepo.findAll().size());

            // Restore backup and verify doc1 is back!
            db.restoreFrom(backupPath);
            assertEquals(2, docRepo.findAll().size());
            assertTrue(db.checkIntegrity(new StringBuilder()));
        }
    }

    @Test
    void migratesLegacyDatabasePreservingExistingDocumentsAndHistory(@TempDir Path tempDir) throws Exception {
        Path legacyDb = tempDir.resolve("legacy.db");
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + legacyDb);
             Statement s = c.createStatement()) {
            s.execute("CREATE TABLE documents(id INTEGER PRIMARY KEY, name TEXT NOT NULL, body TEXT NOT NULL, source TEXT UNIQUE)");
            s.execute("INSERT INTO documents(name, body, source) VALUES('old.txt', 'Legacy java document text', 'C:/old.txt')");
            s.execute("CREATE TABLE history(id INTEGER PRIMARY KEY, query TEXT, mode TEXT, created TEXT DEFAULT CURRENT_TIMESTAMP)");
            s.execute("INSERT INTO history(query, mode) VALUES('java', 'All words')");
        }

        try (DatabaseManager db = new DatabaseManager(legacyDb)) {
            DocumentRepository docRepo = new DocumentRepository(db);
            SearchHistoryRepository histRepo = new SearchHistoryRepository(db);

            List<DocumentRecord> docs = docRepo.findAll();
            assertEquals(1, docs.size());
            assertEquals("old.txt", docs.get(0).name());
            assertEquals("TXT", docs.get(0).fileType());
            assertNotNull(docs.get(0).sha256());

            var history = histRepo.findAll(null, null, 10);
            assertEquals(1, history.size());
            assertEquals("java", history.get(0).query());
        }
    }
}
