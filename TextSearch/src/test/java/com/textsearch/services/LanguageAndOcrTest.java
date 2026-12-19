package com.textsearch.services;

import com.textsearch.engine.TextPreprocessor;
import java.nio.file.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class LanguageAndOcrTest {
    @Test void correctedTextIsSearchableAfterRestart(@TempDir Path dir) throws Exception {
        Path input = Files.writeString(dir.resolve("scan.txt"), "garbled receipt");
        Path db = dir.resolve("library.db");
        try (var app = new com.textsearch.controllers.BackendAppController(db)) {
            app.getDocumentService().importPaths(List.of(input), true);
            long id = app.getDocumentService().getAllDocuments().get(0).id();
            app.getDocumentService().correctExtractedText(id, "corrected invoice");
        }
        try (var app = new com.textsearch.controllers.BackendAppController(db)) {
            var options = com.textsearch.models.SearchQueryOptions.defaults("invoice", com.textsearch.models.SearchMode.ALL_WORDS);
            assertEquals(1, app.getSearchService().executeSearch(options, false).totalMatches());
            assertEquals("garbled receipt", Files.readString(input));
        }
    }
    @Test void retainsHindiVowelSignsAndRejectsDamagedImages(@TempDir Path dir) throws Exception {
        assertEquals(List.of("हिंदी","किताब"),new TextPreprocessor(false,false).rawTokens("हिंदी किताब"));
        Path bad=Files.writeString(dir.resolve("scan.png"),"damaged");
        assertThrows(java.io.IOException.class,()->DocumentExtractor.extract(bad));
    }
}
