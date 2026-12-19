package com.textsearch.services;

import com.textsearch.controllers.BackendAppController;
import com.textsearch.models.AppSettings;
import com.textsearch.models.SearchMode;
import com.textsearch.models.SearchQueryOptions;
import com.textsearch.models.SearchResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SampleCorpusIntegrationTest {

    @Test
    void importsAllSampleDocumentsSearchesPersistsAndExportsCsv(@TempDir Path tempDir) throws Exception {
        Path sampleDir = Path.of("sample_documents");
        assertTrue(Files.isDirectory(sampleDir));

        Path dbPath = tempDir.resolve("corpus.db");
        int importedTotal;
        try (BackendAppController controller = new BackendAppController(dbPath)) {
            BackendDocumentService.ImportReport report = controller.getDocumentService()
                    .importPaths(List.of(sampleDir), true);
            assertEquals(108, report.importedCount());
            assertEquals(0, report.failedCount(), "Unexpected failures: " + report.errors());
            importedTotal = report.importedCount();
            assertFalse(controller.getSettings().removeStopWords());
            assertFalse(controller.getSettings().enableStemming());
            assertEquals(SearchMode.ALL_WORDS, controller.getSettings().defaultSearchMode());
            var parser = controller.getSearchEngine().getPreprocessor();
            for (var document : controller.getDocumentService().getAllDocuments()) {
                String everyTerm = String.join(" ", new java.util.LinkedHashSet<>(parser.rawTokens(document.body())));
                assertFalse(everyTerm.isBlank(), document.name());
                var fullQuery = controller.getSearchService().executeSearch(
                        SearchQueryOptions.defaults(everyTerm, SearchMode.ALL_WORDS), false);
                assertTrue(fullQuery.allHits().stream().anyMatch(hit -> hit.document().id() == document.id()),
                        "All normalized content terms should retrieve " + document.name());
            }
            var common = controller.getSearchService().executeSearch(
                    SearchQueryOptions.defaults("the", SearchMode.ALL_WORDS), false);
            assertTrue(common.totalMatches() > 0);
            var absent = controller.getSearchService().executeSearch(
                    SearchQueryOptions.defaults("the indexoraneverpresenttoken", SearchMode.ALL_WORDS), false);
            assertEquals(0, absent.totalMatches(), "A common word must not make an absent term optional");

            // Verify integrity
            String integrity = controller.getIndexService().validateIntegrity();
            assertFalse(integrity.startsWith("ISSUES"), integrity);

            // Search across all modes
            SearchResponse boolResp = controller.getSearchService().executeSearch(
                    SearchQueryOptions.defaults("(java OR football) AND NOT legacy", SearchMode.BOOLEAN), true);
            assertTrue(boolResp.totalMatches() >= 2);

            SearchResponse phraseResp = controller.getSearchService().executeSearch(
                    SearchQueryOptions.defaults("binary search tree", SearchMode.EXACT_PHRASE), true);
            assertTrue(phraseResp.totalMatches() >= 1);

            for (var entry : java.util.Map.of(
                    "telescope alignment", "observatory_schedule.html",
                    "turbidity sediment", "water_quality.json",
                    "terracotta conservator", "museum_catalog.xml",
                    "meteorological forecast", "TemperatureConverter.java",
                    "walking ridge", "trail_distance.py",
                    "circulation overdue", "community_library.sql",
                    "greenhouse regulator", "greenhouse_inventory.xlsx",
                    "compass tidal", "coastal_navigation.pptx").entrySet()) {
                var response = controller.getSearchService().executeSearch(
                        SearchQueryOptions.defaults(entry.getKey(), SearchMode.ALL_WORDS), false);
                assertTrue(response.allHits().stream().anyMatch(hit -> hit.document().name().equals(entry.getValue())),
                        "Expected to find words inside " + entry.getValue());
            }
            var hiddenScript = controller.getSearchService().executeSearch(
                    SearchQueryOptions.defaults("scriptcanary", SearchMode.ALL_WORDS), false);
            assertEquals(0, hiddenScript.totalMatches());

            // Export CSVs to tempDir
            Path resultsCsv = BackendExportService.exportSearchResults("binary search tree",
                    phraseResp.allHits(), tempDir.resolve("results.csv"));
            assertTrue(Files.size(resultsCsv) > 50);

            Path histCsv = BackendExportService.exportSearchHistory(
                    controller.getSearchService().getHistory(null, null, 50), tempDir.resolve("history.csv"));
            assertTrue(Files.size(histCsv) > 40);

            Path statsCsv = BackendExportService.exportIndexStats(
                    controller.getSearchEngine().getIndex(), tempDir.resolve("index_stats.csv"));
            assertTrue(Files.size(statsCsv) > 100);

            // Update settings with stemming enabled and rebuild
            controller.updateSettings(new AppSettings(false, SearchMode.BOOLEAN, 50, 15, false, true, true), true);
            var everyWord = controller.getSearchService().executeSearch(
                    SearchQueryOptions.defaults("the telescope alignment", SearchMode.ALL_WORDS), false);
            assertTrue(everyWord.allHits().stream().anyMatch(hit -> hit.document().name().equals("observatory_schedule.html")));
            assertTrue(controller.getSearchEngine().getIndex().getAllTerms().contains("the"));
        }

        // Reopen fresh BackendAppController against same SQLite DB and verify persistence
        try (BackendAppController reopened = new BackendAppController(dbPath)) {
            assertEquals(importedTotal, reopened.getSearchEngine().getIndex().getDocumentCount());
            assertFalse(reopened.getSettings().darkTheme());
            assertTrue(reopened.getSettings().enableStemming());
            assertFalse(reopened.getSettings().removeStopWords());
            assertEquals(2, reopened.getSearchService().getTotalSearches());
        }
    }
}
