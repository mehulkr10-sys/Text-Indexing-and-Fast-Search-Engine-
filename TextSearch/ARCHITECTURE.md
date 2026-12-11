# Indexora AI architecture

Swing pages call the application controller and shared services. The Java 17 search engine uses the existing inverted index for keyword retrieval. The optional local HTTP server uses the same search and document services.

SQLite schema v2 adds document activity, duplicate locations and folder snapshots. Schema v3 adds versioned passage vectors, with document hashes used to exclude stale embeddings. Schema v4 adds conversation turns and cached summaries. The migrations add tables and preserve existing records.

AI providers implement a common Java interface. The desktop defaults to disabled AI. Local Ollama runs on loopback, and optional Gemini or OpenAI credentials are session-scoped.
