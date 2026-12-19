package com.textsearch.engine;

import com.textsearch.algorithms.*;
import com.textsearch.models.*;

import java.util.*;

/**
 * Core search engine orchestrating the InvertedIndex, Trie, KMP, Rabin-Karp,
 * Levenshtein fuzzy matcher, Stack-based Boolean evaluator, TF-IDF scorer,
 * MinHeap Top-K selector, Merge Sort, and Quick Sort.
 */
public class BackendSearchEngine {
    private final InvertedIndex index = new InvertedIndex();
    private final Trie trie = new Trie();
    private final TextPreprocessor preprocessor;

    public BackendSearchEngine() {
        this(new TextPreprocessor());
    }

    public BackendSearchEngine(TextPreprocessor preprocessor) {
        this.preprocessor = preprocessor;
    }

    public TextPreprocessor getPreprocessor() {
        return preprocessor;
    }

    public InvertedIndex getIndex() {
        return index;
    }

    public Trie getTrie() {
        return trie;
    }

    public synchronized void rebuild(List<DocumentRecord> documents) {
        long startNs = System.nanoTime();
        index.rebuild(documents, preprocessor::process);
        rebuildTrieFromIndex();
        index.setLastBuildTimeMs(Math.max(1, (System.nanoTime() - startNs) / 1_000_000L));
    }

    public synchronized void indexDocument(DocumentRecord document) {
        List<String> tokens = preprocessor.process(document.body());
        index.addDocument(document, tokens);
        for (String t : tokens) {
            trie.insert(t, 1);
        }
    }

    public synchronized void removeDocument(long documentId) {
        if (index.removeDocument(documentId)) {
            rebuildTrieFromIndex();
        }
    }

    public synchronized void rebuildTrieFromIndex() {
        trie.clear();
        for (String term : index.getAllTerms()) {
            PostingLinkedList pl = index.getPostingList(term);
            int weight = pl == null ? 1 : (int) Math.min(Integer.MAX_VALUE, Math.max(1, pl.getTotalFrequency()));
            trie.insert(term, weight);
        }
    }

    public synchronized List<String> autocomplete(String prefix, int limit) {
        if (prefix == null || prefix.isBlank()) {
            return List.of();
        }
        String norm = TextPreprocessor.normalizeText(prefix.trim());
        // Suggest based on the last token being typed
        String[] parts = norm.split("\\s+");
        String last = parts[parts.length - 1].replaceAll("[^\\p{L}\\p{N}]", "");
        if (last.isEmpty()) {
            return List.of();
        }
        return trie.suggest(last, limit);
    }

    public synchronized SearchResponse search(SearchQueryOptions options) {
        long startNs = System.nanoTime();
        if (options == null || options.query() == null || options.query().isBlank()) {
            return new SearchResponse(List.of(), List.of(), 0, 0, 1, 1, 0.0, List.of(), null);
        }

        String rawQuery = options.query().trim();
        SearchMode mode = options.mode() == null ? SearchMode.ALL_WORDS : options.mode();
        List<String> queryTermsForHighlight = new ArrayList<>();
        CustomHashSet<Long> matchedDocIds;
        CustomHashMap<Long, Double> bonusScores = new CustomHashMap<>();
        CustomHashMap<Long, Integer> explicitOccurrences = new CustomHashMap<>();

        try {
            switch (mode) {
                case ALL_WORDS -> {
                    List<String> tokens = preprocessor.process(rawQuery);
                    if (tokens.isEmpty()) {
                        tokens = preprocessor.rawTokens(rawQuery);
                    }
                    if (tokens.isEmpty()) {
                        return emptyResponse(startNs, null);
                    }
                    queryTermsForHighlight.addAll(tokens);
                    matchedDocIds = index.getDocumentIdSet(tokens.get(0));
                    for (int i = 1; i < tokens.size(); i++) {
                        matchedDocIds = CustomHashSet.intersection(matchedDocIds, index.getDocumentIdSet(tokens.get(i)));
                    }
                }
                case ANY_WORD -> {
                    List<String> tokens = preprocessor.process(rawQuery);
                    if (tokens.isEmpty()) {
                        tokens = preprocessor.rawTokens(rawQuery);
                    }
                    if (tokens.isEmpty()) {
                        return emptyResponse(startNs, null);
                    }
                    queryTermsForHighlight.addAll(tokens);
                    matchedDocIds = new CustomHashSet<>();
                    for (String t : tokens) {
                        matchedDocIds = CustomHashSet.union(matchedDocIds, index.getDocumentIdSet(t));
                    }
                }
                case EXACT_PHRASE -> {
                    String normPhrase = TextPreprocessor.normalizeForPhrase(rawQuery);
                    if (normPhrase.isEmpty()) {
                        return emptyResponse(startNs, null);
                    }
                    queryTermsForHighlight.add(rawQuery);
                    List<String> filterTokens = preprocessor.process(rawQuery);
                    CustomHashSet<Long> candidates;
                    if (!filterTokens.isEmpty()) {
                        candidates = index.getDocumentIdSet(filterTokens.get(0));
                        for (int i = 1; i < filterTokens.size(); i++) {
                            candidates = CustomHashSet.intersection(candidates, index.getDocumentIdSet(filterTokens.get(i)));
                        }
                    } else {
                        candidates = index.getAllDocumentIdSet();
                    }

                    matchedDocIds = new CustomHashSet<>();
                    for (Long docId : candidates.toList()) {
                        DocumentRecord doc = index.getDocument(docId);
                        if (doc == null) {
                            continue;
                        }
                        String normBody = TextPreprocessor.normalizeForPhrase(doc.body());
                        List<Integer> positions = options.useRabinKarpForPhrase()
                                ? RabinKarpMatcher.findAll(normBody, normPhrase, false)
                                : KMPMatcher.findAll(normBody, normPhrase, false);
                        if (!positions.isEmpty()) {
                            matchedDocIds.add(docId);
                            explicitOccurrences.put(docId, positions.size());
                            bonusScores.put(docId, 2.5 * (1.0 + Math.log(positions.size())));
                        }
                    }
                }
                case BOOLEAN -> {
                    matchedDocIds = BooleanExpressionEvaluator.evaluate(
                            rawQuery, index, preprocessor::process, queryTermsForHighlight);
                }
                case PREFIX -> {
                    List<String> rawPrefixes = preprocessor.rawTokens(rawQuery);
                    if (rawPrefixes.isEmpty()) {
                        return emptyResponse(startNs, null);
                    }
                    matchedDocIds = null;
                    for (String prefix : rawPrefixes) {
                        List<String> expanded = trie.findAllWithPrefix(prefix);
                        queryTermsForHighlight.addAll(expanded);
                        CustomHashSet<Long> prefixDocs = new CustomHashSet<>();
                        for (String term : expanded) {
                            prefixDocs = CustomHashSet.union(prefixDocs, index.getDocumentIdSet(term));
                        }
                        matchedDocIds = matchedDocIds == null
                                ? prefixDocs
                                : CustomHashSet.intersection(matchedDocIds, prefixDocs);
                    }
                    if (matchedDocIds == null) {
                        matchedDocIds = new CustomHashSet<>();
                    }
                }
                case FUZZY -> {
                    List<String> rawWords = preprocessor.rawTokens(rawQuery);
                    if (rawWords.isEmpty()) {
                        return emptyResponse(startNs, null);
                    }
                    int maxDist = Math.max(1, options.fuzzyMaxDistance());
                    List<String> vocab = index.getAllTerms();
                    matchedDocIds = new CustomHashSet<>();
                    for (String rw : rawWords) {
                        String token = preprocessor.isEnableStemming() ? TextPreprocessor.stem(rw) : rw;
                        List<LevenshteinDistance.FuzzyMatch> fuzzyMatches =
                                LevenshteinDistance.findClosestMatches(token, vocab, maxDist, 20);
                        for (LevenshteinDistance.FuzzyMatch fm : fuzzyMatches) {
                            queryTermsForHighlight.add(fm.term());
                            CustomHashSet<Long> termDocs = index.getDocumentIdSet(fm.term());
                            double similarityBoost = 1.0 / (1.0 + fm.distance());
                            for (Long docId : termDocs.toList()) {
                                matchedDocIds.add(docId);
                                bonusScores.put(docId, Math.max(bonusScores.getOrDefault(docId, 0.0), similarityBoost));
                            }
                        }
                    }
                }
                case WILDCARD -> {
                    String[] parts = TextPreprocessor.normalizeText(rawQuery).split("\\s+");
                    matchedDocIds = null;
                    for (String part : parts) {
                        String cleaned = part.replaceAll("[^\\p{L}\\p{N}*?]", "");
                        if (cleaned.isEmpty()) {
                            continue;
                        }
                        List<String> matchedTerms = trie.matchWildcard(cleaned, 250);
                        queryTermsForHighlight.addAll(matchedTerms);
                        CustomHashSet<Long> patternDocs = new CustomHashSet<>();
                        for (String term : matchedTerms) {
                            patternDocs = CustomHashSet.union(patternDocs, index.getDocumentIdSet(term));
                        }
                        matchedDocIds = matchedDocIds == null
                                ? patternDocs
                                : CustomHashSet.intersection(matchedDocIds, patternDocs);
                    }
                    if (matchedDocIds == null) {
                        matchedDocIds = new CustomHashSet<>();
                    }
                }
                default -> matchedDocIds = new CustomHashSet<>();
            }
        } catch (IllegalArgumentException ex) {
            double ms = (System.nanoTime() - startNs) / 1_000_000.0;
            return new SearchResponse(List.of(), List.of(), 0, 0, 1, 1, ms, List.of(), ex.getMessage());
        }

        // Deduplicate highlight/scoring terms
        List<String> uniqueTerms = new ArrayList<>(new LinkedHashSet<>(queryTermsForHighlight));

        // Build filtered SearchHits
        List<SearchHit> hits = new ArrayList<>();
        int totalOccurrences = 0;
        for (Long docId : matchedDocIds.toList()) {
            DocumentRecord doc = index.getDocument(docId);
            if (doc == null || !matchesFilters(doc, options)) {
                continue;
            }
            double tfidf = TfIdfCalculator.scoreDocument(docId, uniqueTerms, index);
            double score = tfidf + bonusScores.getOrDefault(docId, 0.0);
            if (mode == SearchMode.BOOLEAN && score == 0.0) {
                score = 0.5; // e.g. pure NOT query matched documents
            }

            int occurrences;
            if (explicitOccurrences.containsKey(docId)) {
                occurrences = explicitOccurrences.get(docId);
            } else {
                occurrences = countOccurrencesInIndex(docId, uniqueTerms);
            }
            totalOccurrences += occurrences;

            List<String> matchedInDoc = new ArrayList<>();
            for (String term : uniqueTerms) {
                if (mode == SearchMode.EXACT_PHRASE) {
                    matchedInDoc.add(term);
                } else {
                    PostingLinkedList pl = index.getPostingList(term);
                    if (pl != null && pl.find(docId) != null) {
                        matchedInDoc.add(term);
                    }
                }
            }
            String snippet = SnippetGenerator.createSnippet(doc.body(),
                    matchedInDoc.isEmpty() ? preprocessor.rawTokens(rawQuery) : matchedInDoc);
            hits.add(new SearchHit(doc, score, occurrences, snippet, matchedInDoc));
        }

        // Apply Top-K selection via MinHeap if capped by maxResults and sorting by descending relevance
        int maxResults = options.maxResults() > 0 ? options.maxResults() : hits.size();
        SearchQueryOptions.SortField sortField = options.sortField() == null
                ? SearchQueryOptions.SortField.RELEVANCE
                : options.sortField();
        boolean ascending = options.sortAscending();

        if (sortField == SearchQueryOptions.SortField.RELEVANCE && !ascending && hits.size() > maxResults) {
            hits = MinHeap.topK(hits, maxResults, Comparator.comparingDouble(SearchHit::score)
                    .thenComparing(h -> h.document().name(), Comparator.reverseOrder()));
        } else {
            Comparator<SearchHit> comparator = buildComparator(sortField, ascending);
            if (options.sortAlgorithm() == SearchQueryOptions.SortAlgorithm.QUICK_SORT) {
                QuickSort.sort(hits, comparator);
            } else {
                MergeSort.sort(hits, comparator);
            }
            if (hits.size() > maxResults) {
                hits = new ArrayList<>(hits.subList(0, maxResults));
            }
        }

        // Spelling suggestions when results are empty or sparse
        List<String> spellingSuggestions = List.of();
        if (hits.isEmpty() && mode != SearchMode.BOOLEAN && mode != SearchMode.WILDCARD) {
            spellingSuggestions = suggestSpellings(rawQuery);
        }

        // Pagination
        int pageSize = options.pageSize() > 0 ? options.pageSize() : 20;
        int totalMatches = hits.size();
        int totalPages = Math.max(1, (int) Math.ceil((double) totalMatches / pageSize));
        int currentPage = Math.max(1, Math.min(options.page(), totalPages));
        int fromIdx = (currentPage - 1) * pageSize;
        int toIdx = Math.min(totalMatches, fromIdx + pageSize);
        List<SearchHit> pageHits = fromIdx < toIdx ? new ArrayList<>(hits.subList(fromIdx, toIdx)) : List.of();

        double elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0;
        return new SearchResponse(pageHits, hits, totalMatches, totalOccurrences,
                currentPage, totalPages, elapsedMs, spellingSuggestions, null);
    }

    private SearchResponse emptyResponse(long startNs, String error) {
        double ms = (System.nanoTime() - startNs) / 1_000_000.0;
        return new SearchResponse(List.of(), List.of(), 0, 0, 1, 1, ms, List.of(), error);
    }

    private int countOccurrencesInIndex(long docId, List<String> terms) {
        int sum = 0;
        for (String t : terms) {
            PostingLinkedList pl = index.getPostingList(t);
            if (pl != null) {
                PostingLinkedList.PostingNode node = pl.find(docId);
                if (node != null) {
                    sum += node.getFrequency();
                }
            }
        }
        return sum;
    }

    private boolean matchesFilters(DocumentRecord doc, SearchQueryOptions opts) {
        if (opts.targetDocumentId() != null && doc.id() != opts.targetDocumentId()) {
            return false;
        }
        if (opts.fileTypeFilter() != null && !opts.fileTypeFilter().isBlank()
                && !"All".equalsIgnoreCase(opts.fileTypeFilter())) {
            if (!opts.fileTypeFilter().equalsIgnoreCase(doc.displayType())) {
                return false;
            }
        }
        if (opts.documentNameFilter() != null && !opts.documentNameFilter().isBlank()) {
            String filter = opts.documentNameFilter().trim().toLowerCase(Locale.ROOT);
            if (doc.name() == null || !doc.name().toLowerCase(Locale.ROOT).contains(filter)) {
                return false;
            }
        }
        if (opts.dateFromFilter() != null && !opts.dateFromFilter().isBlank() && doc.createdAt() != null) {
            String docDate = doc.createdAt().length() >= 10 ? doc.createdAt().substring(0, 10) : doc.createdAt();
            if (docDate.compareTo(opts.dateFromFilter().trim()) < 0) {
                return false;
            }
        }
        if (opts.dateToFilter() != null && !opts.dateToFilter().isBlank() && doc.createdAt() != null) {
            String docDate = doc.createdAt().length() >= 10 ? doc.createdAt().substring(0, 10) : doc.createdAt();
            if (docDate.compareTo(opts.dateToFilter().trim()) > 0) {
                return false;
            }
        }
        return true;
    }

    private Comparator<SearchHit> buildComparator(SearchQueryOptions.SortField field, boolean ascending) {
        Comparator<SearchHit> base = switch (field) {
            case RELEVANCE -> Comparator.comparingDouble(SearchHit::score);
            case FILENAME -> Comparator.comparing(h -> h.document().name().toLowerCase(Locale.ROOT));
            case DATE -> Comparator.comparing(h -> h.document().createdAt() == null ? "" : h.document().createdAt());
            case FREQUENCY -> Comparator.comparingInt(SearchHit::totalOccurrences);
        };
        if (!ascending) {
            base = base.reversed();
        }
        return base.thenComparing(h -> h.document().name().toLowerCase(Locale.ROOT));
    }

    public synchronized List<String> suggestSpellings(String query) {
        List<String> tokens = preprocessor.rawTokens(query);
        if (tokens.isEmpty()) {
            return List.of();
        }
        List<String> vocab = index.getAllTerms();
        List<String> suggestions = new ArrayList<>();
        for (String token : tokens) {
            String check = preprocessor.isEnableStemming() ? TextPreprocessor.stem(token) : token;
            if (index.getPostingList(check) != null) {
                continue;
            }
            List<LevenshteinDistance.FuzzyMatch> closest =
                    LevenshteinDistance.findClosestMatches(check, vocab, 2, 3);
            for (LevenshteinDistance.FuzzyMatch fm : closest) {
                if (!suggestions.contains(fm.term())) {
                    suggestions.add(fm.term());
                }
            }
        }
        return suggestions;
    }

    /**
     * Baseline linear scan across all documents for benchmarking against InvertedIndex.
     */
    public synchronized int linearSearchCount(String rawTerm) {
        List<String> norm = preprocessor.process(rawTerm);
        String target = norm.isEmpty() ? TextPreprocessor.normalizeText(rawTerm.trim()) : norm.get(0);
        if (target.isEmpty()) {
            return 0;
        }
        int matches = 0;
        for (DocumentRecord doc : index.getAllDocuments()) {
            List<String> docTokens = preprocessor.process(doc.body());
            for (String tok : docTokens) {
                if (tok.equals(target)) {
                    matches++;
                    break;
                }
            }
        }
        return matches;
    }
}
