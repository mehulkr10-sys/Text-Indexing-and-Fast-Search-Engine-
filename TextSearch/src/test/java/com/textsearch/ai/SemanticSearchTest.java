package com.textsearch.ai;

import com.textsearch.controllers.BackendAppController;
import java.nio.file.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SemanticSearchTest {
    @Test
    @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named = "indexora.test.qdrant.port", matches = "[0-9]+")
    void queriesRealQdrant(@TempDir Path temp) throws Exception {
        int port = Integer.getInteger("indexora.test.qdrant.port");
        try (var app = new BackendAppController(temp.resolve("live.db"))) {
            Path input = Files.writeString(temp.resolve("live.txt"), "paging and memory tables");
            app.getDocumentService().importPaths(List.of(input), true);
            var search = new SemanticSearch(app);
            var provider = new Mock();
            assertEquals(1, search.index(provider, 128, 16));
            assertEquals(1, search.synchronizeQdrant(provider, 128, 16, port));
            var qdrant = new QdrantIndex(port);
            String collection = qdrant.collection(app.getDatabaseManager().getDbPath().toString(),
                    provider.embeddingModel() + "/128/16", 2);
            qdrant.ensure(collection, 2);
            var evidence = new java.util.ArrayList<VectorRepository.Evidence>();
            new VectorRepository(app.getDatabaseManager()).scan(provider.embeddingModel() + "/128/16", 2, evidence::add);
            qdrant.upsert(collection, "live-test", evidence);
            var hits = qdrant.query(collection, "live-test", new float[]{1, 0}, java.util.Set.of(evidence.get(0).id()));
            assertEquals(1, hits.size());
            assertEquals(1.0, hits.get(0).score(), 0.0001);
        }
    }
    @Test void synchronizesAndQueriesLoopbackQdrant(@TempDir Path temp) throws Exception {
        var server = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        var requests = new java.util.concurrent.CopyOnWriteArrayList<String>();
        server.createContext("/", exchange -> {
            var path = exchange.getRequestURI().getPath();
            requests.add(exchange.getRequestMethod() + " " + path.substring(path.lastIndexOf('/')));
            exchange.getRequestBody().readAllBytes();
            String json = path.endsWith("/query")
                    ? "{\"result\":{\"points\":[{\"payload\":{\"document\":1,\"ordinal\":0},\"score\":1}]}}"
                    : "{\"result\":true}";
            byte[] bytes = json.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(exchange.getRequestMethod().equals("GET") ? 404 : 200, bytes.length);
            try (var out = exchange.getResponseBody()) { out.write(bytes); }
        });
        server.start();
        try (var app = new BackendAppController(temp.resolve("qdrant.db"))) {
            Path file = Files.writeString(temp.resolve("systems.txt"), "paging and memory tables");
            app.getDocumentService().importPaths(List.of(file), true);
            var search = new SemanticSearch(app);
            var provider = new Mock();
            search.index(provider, 128, 16);
            assertEquals(1, search.synchronizeQdrant(provider, 128, 16, server.getAddress().getPort()));
            assertEquals("systems.txt", search.search(provider, "memory", 128, 16, 1, false, .5).get(0).name());
            assertTrue(requests.contains("PUT /points"));
            assertTrue(requests.contains("POST /query"));
        } finally { server.stop(0); }
    }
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
        try (var app=new BackendAppController(db)) {
            app.getDocumentService().importPaths(List.of(file),true);
            var search=new SemanticSearch(app);
            assertEquals(1,search.index(new Mock(),128,16));
            assertEquals(0,search.index(new Mock(),128,16));
        }
        try (var app=new BackendAppController(db)) {
            var search=new SemanticSearch(app);
            var semantic=search.search(new Mock(),"memory",128,16,5,false,.5);
            assertEquals("os.txt",semantic.get(0).name());
            assertEquals(1,semantic.get(0).cosine());
            assertEquals("Keyword + semantic",search.search(new Mock(),"paging",128,16,5,true,.5).get(0).reason());
            String benchmark = search.benchmark(new Mock(), "paging", 128, 16, .5);
            assertEquals(4, benchmark.lines().count());
            assertTrue(benchmark.contains("Hybrid,5,"));
            Files.writeString(file,"revised lecture");
            app.getDocumentService().importPaths(List.of(file),true);
            assertTrue(search.search(new Mock(),"memory",128,16,5,false,.5).isEmpty());
        }
        assertEquals(List.of("abcd","cdef"),SemanticSearch.chunks("abcdef",4,2));
        assertEquals(0,SemanticSearch.cosine(new float[]{0,1},new float[]{1,0}));
    }
}
