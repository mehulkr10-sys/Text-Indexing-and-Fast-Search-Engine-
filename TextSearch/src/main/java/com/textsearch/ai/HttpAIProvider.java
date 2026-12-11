package com.textsearch.ai;

import com.fasterxml.jackson.databind.*;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;

public final class HttpAIProvider implements AIProvider {
    public enum Backend { Disabled, Ollama, OpenAI, Gemini }
    private final Backend backend;
    private final String chat, embedding, key;
    private final URI base;
    private final Duration timeout;
    private final HttpClient http;
    private static final ObjectMapper JSON = new ObjectMapper();

    public HttpAIProvider(Backend backend, String chat, String embedding, String key, Duration timeout) {
        this(backend, chat, embedding, key, timeout, URI.create(switch (backend) {
            case Ollama, Disabled -> "http://127.0.0.1:11434/";
            case OpenAI -> "https://api.openai.com/v1/";
            case Gemini -> "https://generativelanguage.googleapis.com/v1beta/";
        }));
    }

    HttpAIProvider(Backend backend, String chat, String embedding, String key, Duration timeout, URI base) {
        this.backend = backend;
        this.chat = chat.trim();
        this.embedding = embedding.trim();
        this.key = key;
        this.timeout = timeout;
        this.base = base;
        http = HttpClient.newBuilder().connectTimeout(timeout).build();
    }

    public String embeddingModel() { return backend + "/" + embedding; }

    private JsonNode request(String path, Object body) throws IOException, InterruptedException {
        if (backend == Backend.Disabled) throw new IOException("AI is disabled. Choose an AI provider first.");
        var builder = HttpRequest.newBuilder(base.resolve(path)).timeout(timeout);
        if (backend == Backend.Gemini || backend == Backend.OpenAI) {
            if (key == null || key.isBlank()) throw new IOException("Enter a session API key.");
            if (backend == Backend.Gemini) builder.header("x-goog-api-key", key);
            else builder.header("Authorization", "Bearer " + key);
        }
        if (body != null) builder.header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body)));
        var req = builder.build();
        for (int attempt = 0; ; attempt++) {
            var response = http.send(req, HttpResponse.BodyHandlers.ofString());
            int status = response.statusCode();
            if (attempt == 0 && (status == 429 || status == 503)) { Thread.sleep(500); continue; }
            if (status / 100 != 2) throw new IOException(backend + " returned HTTP " + status + ". Check the selected model and credentials.");
            return JSON.readTree(response.body());
        }
    }

    public List<String> models() throws IOException, InterruptedException {
        var data = request(backend == Backend.Ollama ? "api/tags" : "models", null);
        var names = new ArrayList<String>();
        for (var item : data.path(backend == Backend.OpenAI ? "data" : "models")) {
            names.add(item.path(backend == Backend.OpenAI ? "id" : "name").asText().replaceFirst("^models/", ""));
        }
        return names;
    }

    private String geminiPath(String model, String operation) throws IOException {
        if (!model.matches("[a-zA-Z0-9._-]+")) throw new IOException("Invalid Gemini model name.");
        return "models/" + model + ":" + operation;
    }

    public String answer(String system, String prompt) throws IOException, InterruptedException {
        String text;
        if (backend == Backend.Gemini) {
            var response = request(geminiPath(chat, "generateContent"), Map.of(
                    "systemInstruction", Map.of("parts", List.of(Map.of("text", system))),
                    "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt))))));
            text = response.at("/candidates/0/content/parts/0/text").asText();
        } else {
            var response = request(backend == Backend.Ollama ? "api/chat" : "chat/completions",
                    Map.of("model", chat, "stream", false, "messages", List.of(
                            Map.of("role", "system", "content", system), Map.of("role", "user", "content", prompt))));
            text = response.at(backend == Backend.Ollama ? "/message/content" : "/choices/0/message/content").asText();
        }
        if (text.isBlank()) throw new IOException("The provider returned no answer.");
        return text;
    }

    public float[] embed(String input) throws IOException, InterruptedException {
        JsonNode values;
        if (backend == Backend.Gemini) {
            values = request(geminiPath(embedding, "embedContent"), Map.of("content",
                    Map.of("parts", List.of(Map.of("text", input))))).at("/embedding/values");
        } else {
            values = request(backend == Backend.Ollama ? "api/embed" : "embeddings",
                    Map.of("model", embedding, "input", input)).at(backend == Backend.Ollama ? "/embeddings/0" : "/data/0/embedding");
        }
        if (!values.isArray() || values.isEmpty() || values.size() > 65536) throw new IOException("Invalid embedding dimensions.");
        var vector = new float[values.size()];
        for (int i = 0; i < vector.length; i++) {
            vector[i] = (float) values.get(i).asDouble();
            if (!values.get(i).isNumber() || !Float.isFinite(vector[i])) throw new IOException("Invalid embedding value.");
        }
        return vector;
    }
}
