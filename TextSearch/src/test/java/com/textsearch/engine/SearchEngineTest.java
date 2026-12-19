package com.textsearch.engine;

import com.textsearch.models.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SearchEngineTest {
    private BackendSearchEngine engine;

    @BeforeEach
    void setUp() {
        engine = new BackendSearchEngine(new TextPreprocessor(true, false));
        List<DocumentRecord> docs = List.of(
                new DocumentRecord(1L, "dsa.txt", "Binary search tree and inverted index structures in Java."),
                new DocumentRecord(2L, "java_guide.txt", "Java programming language with Swing and FlatLaf desktop UI."),
                new DocumentRecord(3L, "python_ml.txt", "Python automation and machine learning search pipelines."),
                new DocumentRecord(4L, "unicode_doc.txt", "Café naïve résumé — Unicode normalization test with café.")
        );
        engine.rebuild(docs);
    }

    @Test
    void supportsAllSevenSearchModes() {
        // 1. All Words
        SearchResponse allWords = engine.search(SearchQueryOptions.defaults("java search", SearchMode.ALL_WORDS));
        assertEquals(1, allWords.totalMatches());
        assertEquals("dsa.txt", allWords.allHits().get(0).document().name());

        // 2. Any Word
        SearchResponse anyWord = engine.search(SearchQueryOptions.defaults("java python", SearchMode.ANY_WORD));
        assertEquals(3, anyWord.totalMatches());

        // 3. Exact Phrase (KMP & Rabin-Karp)
        SearchResponse kmpPhrase = engine.search(SearchQueryOptions.defaults("binary search tree", SearchMode.EXACT_PHRASE));
        assertEquals(1, kmpPhrase.totalMatches());
        SearchQueryOptions rkOpts = new SearchQueryOptions("binary search tree", SearchMode.EXACT_PHRASE,
                "All", "", "", "", null, SearchQueryOptions.SortField.RELEVANCE, false,
                SearchQueryOptions.SortAlgorithm.QUICK_SORT, true, 2, 1, 20, 100);
        SearchResponse rkPhrase = engine.search(rkOpts);
        assertEquals(1, rkPhrase.totalMatches());

        // 4. Boolean
        SearchResponse boolResp = engine.search(SearchQueryOptions.defaults(
                "(java OR python) AND NOT flatlaf", SearchMode.BOOLEAN));
        assertEquals(2, boolResp.totalMatches());

        // 5. Prefix
        SearchResponse prefixResp = engine.search(SearchQueryOptions.defaults("prog", SearchMode.PREFIX));
        assertEquals(1, prefixResp.totalMatches());
        assertEquals("java_guide.txt", prefixResp.allHits().get(0).document().name());

        // 6. Fuzzy
        SearchResponse fuzzyResp = engine.search(SearchQueryOptions.defaults("algoritm machin", SearchMode.FUZZY));
        assertEquals(1, fuzzyResp.totalMatches());
        assertEquals("python_ml.txt", fuzzyResp.allHits().get(0).document().name());

        // 7. Wildcard
        SearchResponse wildResp = engine.search(SearchQueryOptions.defaults("norm*tion", SearchMode.WILDCARD));
        assertEquals(1, wildResp.totalMatches());
        assertEquals("unicode_doc.txt", wildResp.allHits().get(0).document().name());
    }

    @Test
    void handlesEmptyQueriesInvalidBooleanAndUnicodeText() {
        SearchResponse empty = engine.search(SearchQueryOptions.defaults("   ", SearchMode.ALL_WORDS));
        assertEquals(0, empty.totalMatches());
        assertNull(empty.errorMessage());

        SearchResponse invalidBool = engine.search(SearchQueryOptions.defaults("(java AND", SearchMode.BOOLEAN));
        assertNotNull(invalidBool.errorMessage());
        assertEquals(0, invalidBool.totalMatches());

        // Unicode normalization: "cafe" or "café"
        SearchResponse unicode = engine.search(SearchQueryOptions.defaults("café", SearchMode.ALL_WORDS));
        assertEquals(1, unicode.totalMatches());
        assertEquals(2, unicode.totalOccurrences());
    }

    @Test
    void maintainsConsistencyAfterDocumentDeletionAndSupportsScopedSearch() {
        SearchResponse scoped = engine.search(new SearchQueryOptions(
                "java", SearchMode.ALL_WORDS, "All", "", "", "", 2L,
                SearchQueryOptions.SortField.RELEVANCE, false,
                SearchQueryOptions.SortAlgorithm.MERGE_SORT, false, 2, 1, 20, 100));
        assertEquals(1, scoped.totalMatches());
        assertEquals(2L, scoped.allHits().get(0).document().id());

        engine.removeDocument(1L);
        SearchResponse afterDelete = engine.search(SearchQueryOptions.defaults("inverted", SearchMode.ALL_WORDS));
        assertEquals(0, afterDelete.totalMatches());
        assertTrue(engine.autocomplete("invert", 5).isEmpty());
    }

    @Test
    void handlesLargeSyntheticCollectionCorrectly() {
        List<DocumentRecord> large = SyntheticDatasetGenerator.generate(1000, 99L);
        engine.rebuild(large);
        assertEquals(1000, engine.getIndex().getDocumentCount());

        SearchResponse resp = engine.search(SearchQueryOptions.defaults("binary search tree", SearchMode.EXACT_PHRASE));
        assertTrue(resp.totalMatches() > 0);
        assertTrue(resp.executionTimeMs() < 500.0);
    }
}
