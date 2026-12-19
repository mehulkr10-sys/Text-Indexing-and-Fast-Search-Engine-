package com.textsearch.ai;

import com.textsearch.controllers.BackendAppController;
import com.textsearch.models.SearchMode;
import com.textsearch.models.SearchQueryOptions;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SearchQualityTest {
    @Test void retrievesExpectedDocumentsForMultilingualAndParaphrasedQueries(@TempDir Path folder) throws Exception {
        var memory = Files.writeString(folder.resolve("memory.txt"), "Virtual memory uses paging to map physical frames.");
        var hindi = Files.writeString(folder.resolve("rain.txt"), "जल चक्र में वर्षा और वाष्पीकरण होता है।");
        var distractor = Files.writeString(folder.resolve("finance.txt"), "An investment portfolio comprises assets.");
        try (var app = new BackendAppController(folder.resolve("quality.db"))) {
            app.getDocumentService().importPaths(List.of(memory, hindi, distractor), true);
            var search = new SemanticSearch(app);
            var provider = new FixtureEmbeddings();
            assertEquals(3, search.index(provider, 128, 16));
            var examples = List.of(new Example("virtual memory", "memory.txt", SearchMode.EXACT_PHRASE),
                    new Example("वर्षा", "rain.txt", SearchMode.ALL_WORDS),
                    new Example("address translation", "memory.txt", SearchMode.ALL_WORDS));
            for (var example : examples) {
                var options = SearchQueryOptions.defaults(example.query, example.mode);
                var keywords = app.getSearchService().executeSearch(options, false).allHits();
                if (example.mode == SearchMode.EXACT_PHRASE || example.query.equals("वर्षा")) {
                    assertEquals(example.document, keywords.get(0).document().name(), example.query);
                } else assertTrue(keywords.isEmpty(), example.query);
                for (boolean hybrid : new boolean[]{false, true}) {
                    var results = search.search(provider, example.query, 128, 16, 3, hybrid, .5);
                    assertEquals(example.document, results.get(0).name(), example.query);
                }
            }
            String missing = "volcanology";
            var results = search.search(provider, missing, 128, 16, 3, true, .5);
            assertEquals(GroundedAnswers.INSUFFICIENT, new GroundedAnswers().answer(provider, missing, "", results).text());
        }
    }

    private record Example(String query, String document, SearchMode mode) {}

    private static final class FixtureEmbeddings implements AIProvider {
        public List<String> models() { return List.of("quality-fixture"); }
        public String embeddingModel() { return "quality-fixture"; }
        public String answer(String system, String prompt) { fail("Unsupported questions must not request a generated answer"); return ""; }
        public float[] embed(String input) {
            String text = input.toLowerCase(Locale.ROOT);
            if (text.contains("memory") || text.contains("address translation")) return new float[]{1, 0, 0, 0};
            if (text.contains("वर्षा")) return new float[]{0, 1, 0, 0};
            if (text.contains("portfolio")) return new float[]{0, 0, 1, 0};
            return new float[]{0, 0, 0, 1};
        }
    }
}
