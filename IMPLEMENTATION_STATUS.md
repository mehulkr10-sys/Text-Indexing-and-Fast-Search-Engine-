# Indexora AI implementation status

The pre-upgrade checkpoint is `checkpoint/pre-indexora` at `ba87d9e`. The application uses Java 17, Swing, SQLite schema v3, Maven Shade and the existing custom keyword index. The packaged entry point is `TextSearch/target/textsearch-1.0.jar`.

| Phase | Status | Implementation and verification plan |
| --- | --- | --- |
| 1 | Baseline verified (18 tests and shaded build passed) | Inspect repositories, services, search algorithms and UI entry points. Checkpoint and build the existing tests. |
| 2 | Library and monitoring checkpoint | Schema v2 adds activity, duplicate locations and watch snapshots. Library actions provide favorites, recent opens, containing folders, exact-copy locations and side-by-side word-set similarity. Recursive watching reconciles settled files, persists pause/resume across restart and logs changes. The similar-document scan finds pairs at 80% Jaccard similarity or higher across up to 500 filtered documents. The monitoring preferences dialog persists intervals and exclusions. All 23 automated tests passed. |
| 3 | Provider and storage checkpoint. Added Ollama, Gemini, OpenAI and disabled mode, model discovery, session credentials, cancellation, timeouts, limited retry and a transactional SQLite vector store. Mock Ollama protocol tested. Streaming and live provider validation pending. | Implement configurable providers, session credentials, cancellation, model discovery and versioned SQLite vectors. Test with mock HTTP services. |
| 4 | SQLite semantic and hybrid search implemented. Configurable overlapping chunks, model and hash checks, cosine scores, query cache, weighted reciprocal rank fusion, keyword fallback and match explanations. Qdrant and model digest detection pending. Mock persistence and ranking tests passed. | Add overlapping chunks, incremental embeddings, similarity retrieval, optional Qdrant and weighted hybrid ranking. Verify ordering and offline fallback. |
| 5 | Scoped hybrid RAG, validated citation IDs, named chat sessions, evidence overview and cached hierarchical summaries implemented. Streaming, clickable citations and PDF/DOCX export pending. | Ground chat, overview and hierarchical summaries in retrieved passages. Verify scopes, citations, streaming, history and exports. |
| 6 | Pending | Implement grounded study exercises, scoring, classification and debounced suggestions. Test persistence and selection. |
| 7 | Pending | Integrate optional OCR and speech recognition. Test missing installations, Hindi tokenization and language filters. |
| 8 | Pending | Build bounded interactive knowledge graphs, explicit web search and local personalization. Verify provider consent and history controls. |
| 9 | Pending | Serve a protected loopback browser UI over existing application services. Test input handling and access boundaries. |
| 10 | Pending | Complete branding, navigation, settings, metrics, real benchmarks, 100-document corpus, setup scripts and manuals. Run clean tests, package and runtime smoke tests. |
