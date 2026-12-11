package com.textsearch.ai;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProviderTest {
    @Test void ollamaRequestsUseLocalModelAndReturnRealValues() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String response = switch (exchange.getRequestURI().getPath()) {
                case "/api/tags" -> "{\"models\":[{\"name\":\"local\"}]}";
                case "/api/embed" -> "{\"embeddings\":[[0.5,1]]}";
                case "/api/chat" -> "{\"message\":{\"content\":\"grounded answer\"}}";
                default -> "{}";
            };
            var bytes = response.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            try (var output = exchange.getResponseBody()) { output.write(bytes); }
        });
        server.start();
        try {
            var provider = new HttpAIProvider(HttpAIProvider.Backend.Ollama, "local", "local", "",
                    Duration.ofSeconds(4), URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/"));
            assertEquals(java.util.List.of("local"), provider.models());
            assertArrayEquals(new float[]{.5f, 1f}, provider.embed("sample"));
            assertEquals("grounded answer", provider.answer("system", "question"));
        } finally { server.stop(0); }
    }
}
