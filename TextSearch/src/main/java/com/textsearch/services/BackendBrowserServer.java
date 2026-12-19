package com.textsearch.services;

import com.sun.net.httpserver.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.textsearch.controllers.BackendAppController;
import com.textsearch.models.*;
import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

public final class BackendBrowserServer implements AutoCloseable {
    private final BackendAppController app;
    private final HttpServer server;
    private final ExecutorService workers;
    private final String token=UUID.randomUUID().toString();
    private final ObjectMapper json=new ObjectMapper();
    private final String host;
    private final java.util.function.Supplier<com.textsearch.ai.AIProvider> ai;
    public BackendBrowserServer(BackendAppController app) throws IOException {
        this(app, () -> new com.textsearch.ai.HttpAIProvider(com.textsearch.ai.HttpAIProvider.Backend.Ollama,
                System.getProperty("indexora.browser.model", "qwen2.5:1.5b"), "nomic-embed-text", "",
                java.time.Duration.ofSeconds(45)));
    }
    BackendBrowserServer(BackendAppController app, java.util.function.Supplier<com.textsearch.ai.AIProvider> ai) throws IOException {
        this.app=app;
        this.ai=ai;
        server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),8);
        host="127.0.0.1:"+server.getAddress().getPort();
        workers=Executors.newFixedThreadPool(2,task -> { var t=new Thread(task,"indexora-browser"); t.setDaemon(true); return t; });
        server.setExecutor(workers);
        server.createContext("/",this::handle);
        server.start();
    }
    public URI address(){ return URI.create("http://"+host+"/#"+token); }
    private void handle(HttpExchange ex) throws IOException {
        try {
            var headers=ex.getResponseHeaders();
            headers.set("Cache-Control","no-store"); headers.set("X-Content-Type-Options","nosniff");
            headers.set("Referrer-Policy","no-referrer"); headers.set("X-Frame-Options","DENY");
            headers.set("Content-Security-Policy","default-src 'self'; script-src 'self'; img-src 'self' blob:; style-src 'self' 'unsafe-inline'; frame-ancestors 'none'; object-src 'none'");
            String origin=ex.getRequestHeaders().getFirst("Origin");
            if(!host.equals(ex.getRequestHeaders().getFirst("Host")) || (origin!=null && !origin.equals("http://"+host))) {
                send(ex,403,"text/plain","Forbidden"); return;
            }
            String path=ex.getRequestURI().getPath();
            boolean aiRequest=path.equals("/ask");
            boolean pdfRequest = path.equals("/pdf-citation");
            if (!((aiRequest || pdfRequest) ? ex.getRequestMethod().equals("POST") : ex.getRequestMethod().equals("GET"))) {
                send(ex,405,"text/plain","Method unavailable"); return;
            }
            if(path.equals("/") || path.equals("/app.js")) {
                String resource=path.equals("/")?"frontend-search.html":"frontend-search.js";
                try(var in=BackendBrowserServer.class.getResourceAsStream("/browser/"+resource)) {
                    send(ex,200,path.equals("/")?"text/html":"application/javascript",new String(Objects.requireNonNull(in).readAllBytes(),StandardCharsets.UTF_8));
                }
                return;
            }
            if(!token.equals(ex.getRequestHeaders().getFirst("X-Indexora-Token"))) { send(ex,403,"text/plain","Forbidden"); return; }
            if (aiRequest) { answer(ex); return; }
            if (pdfRequest) { pdfCitation(ex); return; }
            String query=Objects.toString(ex.getRequestURI().getRawQuery(),"");
            if(query.length()>4096) { send(ex,400,"text/plain","Query too long"); return; }
            if(path.equals("/search")) {
                String term=URLDecoder.decode(query,StandardCharsets.UTF_8);
                var result=app.getSearchService().executeSearch(SearchQueryOptions.defaults(term,SearchMode.ANY_WORD),false);
                var hits=result.pageHits().stream().map(h -> Map.of("title",h.document().name(),"snippet",h.snippet(),
                        "score",h.score(),"id",h.document().id())).toList();
                send(ex,200,"application/json",json.writeValueAsString(Map.of("total",result.totalMatches(),"ms",result.executionTimeMs(),"hits",hits)));
            } else if(path.equals("/preview")) {
                var doc=new com.textsearch.repositories.DocumentRepository(app.getDatabaseManager()).findById(Long.parseLong(query));
                if(doc.isEmpty()) { send(ex,404,"text/plain","Document unavailable"); return; }
                String body=doc.get().body();
                send(ex,200,"text/plain",body.substring(0,Math.min(24000,body.length())));
            } else if(path.equals("/analytics")) {
                send(ex,200,"application/json",json.writeValueAsString(Map.of("searches",app.getSearchService().getTotalSearches(),
                        "bytes",app.getDatabaseManager().getDatabaseSizeBytes(),"types",app.getDocumentService().getDocumentTypeDistribution())));
            } else send(ex,404,"text/plain","Unknown route");
        } catch(Exception error) { send(ex,400,"text/plain","Request could not be processed."); }
        finally { ex.close(); }
    }

    private void pdfCitation(HttpExchange exchange) throws Exception {
        byte[] bytes = exchange.getRequestBody().readNBytes(32769);
        if (bytes.length > 32768) { send(exchange, 400, "text/plain", "Passage too long."); return; }
        var request = json.readTree(bytes);
        if (request == null || !request.isObject()) { send(exchange, 400, "text/plain", "Passage required."); return; }
        var source = new com.textsearch.repositories.DocumentRepository(app.getDatabaseManager()).findById(request.path("id").asLong());
        if (source.isEmpty()) { send(exchange, 404, "text/plain", "Document unavailable."); return; }
        var page = PdfCitationPreview.render(source.get(), request.path("passage").asText());
        if (page.isEmpty()) { send(exchange, 404, "text/plain", "No unique PDF page match."); return; }
        var buffer = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(page.get().image(), "png", buffer);
        exchange.getResponseHeaders().set("Content-Type", "image/png");
        exchange.getResponseHeaders().set("X-Indexora-Page", Integer.toString(page.get().number()));
        exchange.sendResponseHeaders(200, buffer.size());
        buffer.writeTo(exchange.getResponseBody());
    }

    private void answer(HttpExchange ex) throws IOException {
        byte[] body = ex.getRequestBody().readNBytes(4097);
        if (body.length > 4096) { send(ex, 400, "text/plain", "Question too large"); return; }
        var request = json.readTree(body);
        if (request == null || !request.isObject()) { send(ex, 400, "text/plain", "Question required"); return; }
        String question = request.path("question").asText().strip();
        String previous = request.path("previous").asText().strip();
        if (question.isEmpty()) { send(ex, 400, "text/plain", "Question required"); return; }
        var result = app.getSearchService().executeSearch(SearchQueryOptions.defaults(question + " " + previous, SearchMode.ANY_WORD), false);
        var evidence = result.pageHits().stream().limit(5).map(hit -> new com.textsearch.ai.SemanticSearch.Result(
                hit.document().id(), hit.document().name(), null, hit.snippet(), -1, 0, hit.score(), "Keyword")).toList();
        try {
            var answer = new com.textsearch.ai.GroundedAnswers().answer(ai.get(), question, previous, evidence);
            send(ex, 200, "application/json", json.writeValueAsString(Map.of("answer", answer.text(),
                    "sources", answer.citations().stream().map(citation -> Map.of(
                            "id", citation.source().id(), "name", citation.source().name(),
                            "label", citation.label(), "passage", citation.source().text())).toList())));
        } catch (Exception error) {
            if (error instanceof InterruptedException) Thread.currentThread().interrupt();
            send(ex, 503, "text/plain", "Local Ollama is unavailable or the selected model is missing.");
        }
    }
    private void send(HttpExchange ex,int status,String type,String body) throws IOException {
        byte[] data=body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type",type+"; charset=utf-8");
        ex.sendResponseHeaders(status,data.length);
        ex.getResponseBody().write(data);
    }
    public void close(){ server.stop(0); workers.shutdownNow(); }
}
