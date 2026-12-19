package com.textsearch.services;

import com.textsearch.controllers.BackendAppController;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class BrowserInterfaceTest {
    @Test void requiresTokenAndSearchesExistingLibrary(@TempDir Path dir) throws Exception {
        try (var app = new BackendAppController(dir.resolve("test.db"));
             var browser = new BackendBrowserServer(app, () -> new com.textsearch.ai.AIProvider() {
                 public java.util.List<String> models() { return java.util.List.of("test"); }
                 public String embeddingModel() { return "test"; }
                 public float[] embed(String text) { return new float[]{1}; }
                 public String answer(String system, String prompt) { return "Paging is discussed [S1]."; }
             })) {
            app.getDocumentService().importPaths(List.of(Files.writeString(dir.resolve("notes.txt"), "paging lecture")), true);
            var endpoint = browser.address().resolve("/search?paging");
            var client = HttpClient.newHttpClient();
            assertEquals(403, client.send(HttpRequest.newBuilder(endpoint).build(), HttpResponse.BodyHandlers.discarding()).statusCode());
            var reply = client.send(HttpRequest.newBuilder(endpoint)
                    .header("X-Indexora-Token", browser.address().getFragment()).build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, reply.statusCode());
            assertTrue(reply.body().contains("notes.txt"));
            var ask = HttpRequest.newBuilder(browser.address().resolve("/ask"))
                    .header("X-Indexora-Token", browser.address().getFragment())
                    .POST(HttpRequest.BodyPublishers.ofString("{\"question\":\"paging\"}")).build();
            var answer = client.send(ask, HttpResponse.BodyHandlers.ofString());
            assertEquals(200, answer.statusCode());
            assertTrue(answer.body().contains("Paging is discussed [S1]"));
            assertTrue(answer.body().contains("notes.txt"));
        }
    }
}
