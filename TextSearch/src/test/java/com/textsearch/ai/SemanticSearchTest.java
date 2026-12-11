package com.textsearch.ai;

import com.textsearch.controllers.AppController;
import java.nio.file.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SemanticSearchTest {
    static final class Mock implements AIProvider {
        public List<String> models() { return List.of("mock"); }
        public String embeddingModel() { return "mock:v1"; }
        public String answer(String system,String prompt) { return "From the evidence"; }
        public float[] embed(String text) {
            return text.contains("memory") || text.contains("paging") ? new float[]{1,0} : new float[]{0,1};
        }
    }
    @Test void indexesOnlyChangesAndRetrievesPersistedPassages(@TempDir Path temp) throws Exception {
        Path file=Files.writeString(temp.resolve("os.txt"),"paging uses address translation");
        Path db=temp.resolve("library.db");
        try (var app=new AppController(db)) {
            app.getDocumentService().importPaths(List.of(file),true);
            var search=new SemanticSearch(app);
            assertEquals(1,search.index(new Mock(),128,16));
            assertEquals(0,search.index(new Mock(),128,16));
        }
        try (var app=new AppController(db)) {
            var search=new SemanticSearch(app);
            var semantic=search.search(new Mock(),"memory",128,16,5,false,.5);
            assertEquals("os.txt",semantic.get(0).name());
            assertEquals(1,semantic.get(0).cosine());
            assertEquals("Keyword + semantic",search.search(new Mock(),"paging",128,16,5,true,.5).get(0).reason());
            Files.writeString(file,"revised lecture");
            app.getDocumentService().importPaths(List.of(file),true);
            assertTrue(search.search(new Mock(),"memory",128,16,5,false,.5).isEmpty());
        }
        assertEquals(List.of("abcd","cdef"),SemanticSearch.chunks("abcdef",4,2));
        assertEquals(0,SemanticSearch.cosine(new float[]{0,1},new float[]{1,0}));
    }
}
