package com.textsearch.services;

import com.textsearch.controllers.AppController;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class BrowserInterfaceTest {
    @Test void requiresTokenAndSearchesExistingLibrary(@TempDir Path dir) throws Exception {
        try (var app = new AppController(dir.resolve("test.db"));
             var browser = new BrowserInterface(app)) {
            app.getDocumentService().importPaths(List.of(Files.writeString(dir.resolve("notes.txt"), "paging lecture")), true);
            var endpoint = browser.address().resolve("/search?paging");
            var client = HttpClient.newHttpClient();
            assertEquals(403, client.send(HttpRequest.newBuilder(endpoint).build(), HttpResponse.BodyHandlers.discarding()).statusCode());
            var reply = client.send(HttpRequest.newBuilder(endpoint)
                    .header("X-Indexora-Token", browser.address().getFragment()).build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, reply.statusCode());
            assertTrue(reply.body().contains("notes.txt"));
        }
    }
}
