package com.textsearch.services;

import com.sun.net.httpserver.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.textsearch.controllers.AppController;
import com.textsearch.models.*;
import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

public final class BrowserInterface implements AutoCloseable {
    private final AppController app;
    private final HttpServer server;
    private final ExecutorService workers;
    private final String token=UUID.randomUUID().toString();
    private final ObjectMapper json=new ObjectMapper();
    private final String host;
    public BrowserInterface(AppController app) throws IOException {
        this.app=app;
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
            headers.set("Content-Security-Policy","default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; frame-ancestors 'none'; object-src 'none'");
            String origin=ex.getRequestHeaders().getFirst("Origin");
            if(!host.equals(ex.getRequestHeaders().getFirst("Host")) || (origin!=null && !origin.equals("http://"+host))) {
                send(ex,403,"text/plain","Forbidden"); return;
            }
            if(!ex.getRequestMethod().equals("GET")) { send(ex,405,"text/plain","GET required"); return; }
            String path=ex.getRequestURI().getPath();
            if(path.equals("/") || path.equals("/app.js")) {
                String resource=path.equals("/")?"index.html":"app.js";
                try(var in=BrowserInterface.class.getResourceAsStream("/browser/"+resource)) {
                    send(ex,200,path.equals("/")?"text/html":"application/javascript",new String(Objects.requireNonNull(in).readAllBytes(),StandardCharsets.UTF_8));
                }
                return;
            }
            if(!token.equals(ex.getRequestHeaders().getFirst("X-Indexora-Token"))) { send(ex,403,"text/plain","Forbidden"); return; }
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
    private void send(HttpExchange ex,int status,String type,String body) throws IOException {
        byte[] data=body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type",type+"; charset=utf-8");
        ex.sendResponseHeaders(status,data.length);
        ex.getResponseBody().write(data);
    }
    public void close(){ server.stop(0); workers.shutdownNow(); }
}
