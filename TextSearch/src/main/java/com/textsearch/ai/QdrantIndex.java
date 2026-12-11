package com.textsearch.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

final class QdrantIndex {
    record Hit(long documentId, int ordinal, double score) {}
    private final URI server;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final ObjectMapper json = new ObjectMapper();

    QdrantIndex(int port) { server = URI.create("http://127.0.0.1:" + port + "/"); }

    String collection(String library, String model, int dimensions) {
        return "indexora_" + UUID.nameUUIDFromBytes((library + "\n" + model + "\n" + dimensions)
                .getBytes(StandardCharsets.UTF_8)).toString().replace("-", "");
    }

    void ensure(String collection, int dimensions) throws IOException, InterruptedException {
        var lookup = send("GET", "collections/" + collection, null);
        if (lookup.statusCode() == 404) {
            require(send("PUT", "collections/" + collection, Map.of("vectors", Map.of("size", dimensions, "distance", "Cosine"))));
        } else require(lookup);
    }

    void upsert(String collection, String snapshot, List<VectorRepository.Evidence> entries) throws IOException, InterruptedException {
        var points = new ArrayList<Map<String,Object>>(entries.size());
        for (var entry : entries) {
            String id = UUID.nameUUIDFromBytes((entry.id() + "/" + entry.ordinal()).getBytes(StandardCharsets.UTF_8)).toString();
            points.add(Map.of("id", id, "vector", entry.passage().vector(), "payload",
                    Map.of("document", entry.id(), "ordinal", entry.ordinal(), "snapshot", snapshot)));
        }
        require(send("PUT", "collections/" + collection + "/points?wait=true", Map.of("points", points)));
    }

    List<Hit> query(String collection, String snapshot, float[] vector, Set<Long> scope) throws IOException, InterruptedException {
        var query = new HashMap<String,Object>(Map.of("query", vector, "limit", 200, "with_payload", true));
        var filters = new ArrayList<Object>();
        filters.add(Map.of("key", "snapshot", "match", Map.of("value", snapshot)));
        if (!scope.isEmpty()) filters.add(Map.of("key", "document", "match", Map.of("any", scope)));
        query.put("filter", Map.of("must", filters));
        var result = require(send("POST", "collections/" + collection + "/points/query", query));
        var hits = new ArrayList<Hit>();
        for (var item : result.at("/result/points")) {
            hits.add(new Hit(item.at("/payload/document").asLong(), item.at("/payload/ordinal").asInt(), item.path("score").asDouble()));
        }
        return hits;
    }

    private HttpResponse<String> send(String method, String path, Object payload) throws IOException, InterruptedException {
        var builder = HttpRequest.newBuilder(server.resolve(path)).timeout(Duration.ofSeconds(10));
        if (payload == null) builder.GET();
        else builder.header("Content-Type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload)));
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode require(HttpResponse<String> response) throws IOException {
        if (response.statusCode() / 100 != 2) throw new IOException("Loopback Qdrant returned HTTP " + response.statusCode());
        return json.readTree(response.body());
    }
}
