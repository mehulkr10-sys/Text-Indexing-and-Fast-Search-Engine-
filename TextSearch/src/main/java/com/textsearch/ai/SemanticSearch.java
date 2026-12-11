package com.textsearch.ai;

import com.textsearch.controllers.AppController;
import com.textsearch.models.*;
import com.textsearch.repositories.DocumentRepository;
import java.io.IOException;
import java.util.*;

public final class SemanticSearch {
    public record Result(long id, String name, String path, String text, int ordinal, double cosine, double rank, String reason) {}
    private final AppController controller;
    private final VectorRepository vectors;
    private final Map<String,float[]> cache = Collections.synchronizedMap(new LinkedHashMap<>(32,.75f,true) {
        protected boolean removeEldestEntry(Map.Entry<String,float[]> entry) { return size() > 32; }
    });
    public SemanticSearch(AppController controller) {
        this.controller = controller;
        vectors = new VectorRepository(controller.getDatabaseManager());
    }

    public static List<String> chunks(String text, int size, int overlap) {
        if (size < 2 || overlap < 0 || overlap >= size) throw new IllegalArgumentException("Invalid chunk boundaries.");
        List<String> chunks = new ArrayList<>();
        for (int start = 0; start < text.length();) {
            int end = Math.min(text.length(), start + size);
            if (end < text.length() && Character.isLowSurrogate(text.charAt(end))) end--;
            String part = text.substring(start, end).strip();
            if (!part.isEmpty()) chunks.add(part);
            if (end >= text.length()) break;
            int next = Math.max(start + 1, end - overlap);
            if (Character.isLowSurrogate(text.charAt(next))) next++;
            start = next;
        }
        return chunks;
    }

    public static double cosine(float[] a, float[] b) {
        if (a.length != b.length) throw new IllegalArgumentException("Incompatible embedding dimensions.");
        double dot = 0, aa = 0, bb = 0;
        for (int i=0; i<a.length; i++) {
            double x=a[i], y=b[i];
            dot += x*y; aa += x*x; bb += y*y;
        }
        return aa == 0 || bb == 0 ? 0 : dot / Math.sqrt(aa*bb);
    }

    private static String identity(AIProvider provider, int size, int overlap) throws IOException, InterruptedException {
        return provider.embeddingRevision() + "/" + size + "/" + overlap;
    }

    public int index(AIProvider provider, int size, int overlap) throws Exception {
        var repo = new DocumentRepository(controller.getDatabaseManager());
        List<Long> ids = controller.getDatabaseManager().execute(c -> {
            var result = new ArrayList<Long>();
            try (var st=c.createStatement(); var rows=st.executeQuery("SELECT id FROM documents WHERE sha256 IS NOT NULL ORDER BY id")) {
                while(rows.next()) result.add(rows.getLong(1));
            }
            return result;
        });
        if (ids.isEmpty()) return 0;
        String model = identity(provider,size,overlap);
        int dimensions = provider.embed("dimension check").length, updated = 0;
        cache.clear();
        for (long id : ids) {
            if (Thread.interrupted()) throw new InterruptedException();
            var found = repo.findById(id);
            if (found.isEmpty()) continue;
            var doc = found.get();
            if (vectors.current(id,doc.sha256(),model,dimensions)) continue;
            if (doc.body().length() > 2_000_000) throw new IOException("Document exceeds the vector indexing limit: " + doc.name());
            var passages = new ArrayList<VectorRepository.Passage>();
            for (String text : chunks(doc.body(),size,overlap)) {
                var vector = provider.embed(text);
                if (vector.length != dimensions) throw new IOException("Embedding dimensions changed. Retry indexing.");
                passages.add(new VectorRepository.Passage(text,vector));
            }
            if (!passages.isEmpty() && vectors.replace(id,doc.sha256(),model,passages)) updated++;
        }
        return updated;
    }

    public List<Result> search(AIProvider provider, String query, int size, int overlap, int k, boolean hybrid, double weight) throws Exception {
        return search(provider,query,size,overlap,k,hybrid,weight,Set.of());
    }

    public List<Result> search(AIProvider provider, String query, int size, int overlap, int k, boolean hybrid, double weight, Set<Long> scope) throws Exception {
        if (query.isBlank() || k < 1 || k > 100 || weight < 0 || weight > 1) throw new IllegalArgumentException("Invalid search options.");
        String model;
        float[] embedding;
        try {
            model = identity(provider,size,overlap);
            String key = model + "\n" + query;
            embedding = cache.get(key);
            if (embedding == null) { embedding=provider.embed(query); cache.put(key,embedding); }
        } catch (IOException failure) {
            if (!hybrid) throw failure;
            return controller.getSearchService().executeSearch(SearchQueryOptions.defaults(query,SearchMode.ANY_WORD),false)
                    .allHits().stream().filter(hit -> scope.isEmpty() || scope.contains(hit.document().id())).limit(k)
                    .map(hit -> new Result(hit.document().id(),hit.document().name(),hit.document().filePath(),
                            hit.snippet(),-1,0,hit.score(),"Keyword (AI unavailable)")).toList();
        }
        final float[] vector = embedding;
        var best = new HashMap<Long,Result>();
        vectors.scan(model,vector.length,e -> {
            if (!scope.isEmpty() && !scope.contains(e.id())) return;
            double score = cosine(vector,e.passage().vector());
            var previous = best.get(e.id());
            if (previous == null || previous.cosine() < score) best.put(e.id(),
                    new Result(e.id(),e.name(),e.path(),e.passage().text(),e.ordinal(),score,score,"Semantic"));
        });
        var ranked = new PriorityQueue<Result>(Comparator.comparingDouble(Result::cosine).reversed().thenComparingLong(Result::id));
        ranked.addAll(best.values());
        var merged = new HashMap<Long,Result>();
        for (int i=1; !ranked.isEmpty() && i<=Math.max(100,k); i++) {
            var r = ranked.remove();
            merged.put(r.id(),new Result(r.id(),r.name(),r.path(),r.text(),r.ordinal(),r.cosine(),
                    hybrid ? weight/(60+i) : r.cosine(),r.reason()));
        }
        if (hybrid) {
            int i=0;
            for (var hit : controller.getSearchService().executeSearch(SearchQueryOptions.defaults(query,SearchMode.ANY_WORD),false).allHits()) {
                var doc=hit.document();
                if (!scope.isEmpty() && !scope.contains(doc.id())) continue;
                var r=merged.get(doc.id());
                double contribution=(1-weight)/(60 + ++i);
                merged.put(doc.id(),r == null ? new Result(doc.id(),doc.name(),doc.filePath(),hit.snippet(),-1,0,contribution,"Keyword") :
                        new Result(r.id(),r.name(),r.path(),r.text(),r.ordinal(),r.cosine(),r.rank()+contribution,"Keyword + semantic"));
            }
        }
        return merged.values().stream().sorted(Comparator.comparingDouble(Result::rank).reversed()
                .thenComparingLong(Result::id)).limit(k).toList();
    }
}
