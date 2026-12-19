# TextSearch – Comprehensive Project Guide

## 1. Introduction
**TextSearch** is a Windows desktop document indexing and fast full-text search engine engineered with Java 17/21, Java Swing + FlatLaf, SQLite, Apache PDFBox, Apache POI, Jsoup, and JFreeChart. Unlike toy keyword scanners that re-read files linearly on every search, TextSearch builds and persists an inverted index, posting linked lists, and a prefix Trie, delivering sub-millisecond indexed lookups alongside rich Boolean, exact-phrase, fuzzy, prefix, and wildcard search modes.

## 2. Problem Statement
Students, researchers, and engineers accumulate dozens or thousands of heterogeneous documents (`.txt`, `.pdf`, `.docx`, `.csv`, `.md`, `.html`) across folders. Standard OS filename search does not inspect document contents, while naive linear text scanning slows down as collections grow and lacks relevance ranking, phrase matching, Boolean logic, or spelling tolerance.

## 3. Objectives
- Build an offline, responsive Windows desktop application with modern UI/UX (Dark/Light FlatLaf themes, collapsible sidebar, toast alerts, background `SwingWorker` execution).
- Implement core search engine data structures and algorithms manually (`InvertedIndex`, `CustomHashMap`, `CustomHashSet`, `PostingLinkedList`, `Trie`, `KMPMatcher`, `RabinKarpMatcher`, `LevenshteinDistance`, `MergeSort`, `QuickSort`, `MinHeap`, `TfIdfCalculator`, `BooleanExpressionEvaluator` with `CustomStack`).
- Persist documents, index terms, postings, search history, statistics, tags, settings, and indexing logs reliably in SQLite with transactions and schema migrations.
- Provide objective performance benchmarking comparing equivalent algorithms using JFreeChart.

## 4. System Architecture (Modular MVC)
```text
+-------------------------------------------------------------------+
|                        UI Layer (com.textsearch.ui)               |
|  FrontendMainWindow | SidebarNav | Dashboard | Search | Library | Index    |
|  History   | Analytics  | Settings  | About  | ToastNotification  |
+----------------------------------+--------------------------------+
                                   | calls / SwingWorker
                                   v
+-------------------------------------------------------------------+
|                 Controller (com.textsearch.controllers)           |
|                           BackendAppController                           |
+------------------+-----------------------------------+------------+
                   |                                   |
                   v                                   v
+-----------------------------------+  +----------------------------+
| Services (com.textsearch.services)|  | Engine & DSA               |
| BackendDocumentService | BackendSearchService   |  | (engine / algorithms)      |
| BackendIndexService    | BackendBenchmarkService|  | BackendSearchEngine, InvertedIndex|
| BackendExportService   | BackendBackupService   |  | Trie, KMP, RabinKarp, etc. |
+------------------+----------------+  +----------------------------+
                   |
                   v
+-------------------------------------------------------------------+
|         Repositories & Database (repositories / database)         |
| DocumentRepository | IndexRepository | SearchHistoryRepository    |
| SettingsRepository | AnalyticsRepository | DatabaseManager (SQLite)|
+-------------------------------------------------------------------+
```

## 5. SQLite Database Schema & ER Diagram

```mermaid
erDiagram
    DOCUMENTS ||--o{ POSTINGS : "indexed_in"
    TERMS ||--o{ POSTINGS : "appears_in"
    DOCUMENTS ||--o{ DOCUMENT_TAGS : "labeled_with"

    DOCUMENTS {
        INTEGER id PK
        TEXT name
        TEXT file_path UK
        TEXT file_type
        INTEGER file_size
        TEXT sha256
        INTEGER word_count
        TEXT category
        TEXT body
        TEXT indexed_at
        TEXT created_at
        TEXT updated_at
    }
    TERMS {
        INTEGER id PK
        TEXT term UK
        INTEGER document_frequency
        INTEGER total_frequency
    }
    POSTINGS {
        INTEGER term_id PK, FK
        INTEGER document_id PK, FK
        INTEGER frequency
        TEXT positions
    }
    DOCUMENT_TAGS {
        INTEGER id PK
        INTEGER document_id FK
        TEXT tag
    }
    SEARCH_HISTORY {
        INTEGER id PK
        TEXT query
        TEXT mode
        INTEGER result_count
        REAL execution_time_ms
        TEXT created_at
    }
    SEARCH_STATISTICS {
        INTEGER id PK
        TEXT keyword UK
        INTEGER search_count
        TEXT last_searched_at
    }
    APPLICATION_SETTINGS {
        TEXT setting_key PK
        TEXT setting_value
        TEXT updated_at
    }
    INDEXING_LOGS {
        INTEGER id PK
        TEXT action
        INTEGER document_count
        INTEGER term_count
        REAL duration_ms
        TEXT status
        TEXT details
        TEXT created_at
    }
```

## 6. Application Workflow
1. **Startup**: `Main` initializes `AppLogger` and `BackendAppController`. `DatabaseManager` opens `data/search.db`, enables `PRAGMA foreign_keys = ON` and `WAL` mode, runs `SchemaMigrator` (preserving any legacy `documents`/`history` rows), loads `AppSettings`, and `BackendIndexService` restores persisted `terms`/`postings` into `InvertedIndex` and `Trie` (or rebuilds if needed).
2. **Import & Preprocessing**: `DocumentExtractor` detects file type, extracts text, computes `SHA-256` to reject duplicate content, and passes text through `TextPreprocessor` (NFKC Unicode normalization -> lowercase -> tokenization -> optional stop-word removal -> optional stemming).
3. **Indexing**: `InvertedIndex` records `(docId, frequency, tokenPositions)` in `PostingLinkedList` nodes inside `CustomHashMap` and updates `Trie`. `IndexRepository` commits changes transactionally to SQLite.
4. **Search & Ranking**: `BackendSearchEngine` resolves candidates via `InvertedIndex`, `Trie`, `KMPMatcher`, `RabinKarpMatcher`, `LevenshteinDistance`, or `BooleanExpressionEvaluator`, scores via `TfIdfCalculator`, selects Top-K via `MinHeap` or sorts via `MergeSort`/`QuickSort`, generates contextual snippets, and logs execution time to `search_history`.

## 7. User Manual
- **Import Documents**: Go to **Document Library** (or press `Ctrl+O`), click **Upload Files** / **Import Folder**, drag-and-drop files onto the window, or click **Load Samples** to import the 60 bundled educational documents.
- **Search**: Go to **Search Engine** (`Ctrl+2` or `Ctrl+F`), type a query, pick a mode (`All Words`, `Any Word`, `Exact Phrase`, `Boolean`, `Prefix`, `Fuzzy`, `Wildcard`), refine with filters/sorting, click a result row to inspect highlighted matches, or export results to CSV.
- **Inspect Data Structures**: Open **Index Manager** (`Ctrl+4`) to search any indexed keyword and view its `PostingLinkedList` nodes (`Doc ID`, `Frequency`, `Word Positions`), run integrity checks, or recover/rebuild the index.
- **Run Benchmarks**: Open **Performance Analytics** (`Ctrl+6`), choose either the active library or a synthetic corpus (`100` to `5,000` documents), and click **Run Benchmark Suite**.
- **Backup & Settings**: Open **Settings** (`Ctrl+7`) to toggle Dark/Light theme, font size, stop-word removal, stemming, or create/restore SQLite backups.

## 8. Known Limitations
- **Scanned PDFs**: PDFBox extracts embedded text streams only; image-only scanned PDFs do not contain extractable text and are clearly reported as unsupported without OCR.
- **Single-User Embedded Storage**: SQLite is ideal for local desktop use; concurrent multi-user network writes are outside scope.
- **English Stemmer**: The built-in suffix stemmer targets English inflections.

## 9. Future Enhancements
- Optional Tesseract OCR integration for scanned PDFs.
- Synonym expansion and BM25 ranking toggle alongside TF-IDF.
- Background directory watcher for automatic live folder synchronization.
- Windows native `.msi`/`.exe` installer packaging via `jpackage` (requires WiX Toolset on Windows).

## 10. Step-by-Step College Demonstration Guide
1. **Launch** via `run.bat` or `java -jar target\textsearch-1.0.jar`. Show the empty/initial **Dashboard**.
2. **Import**: Open **Document Library** -> click **Load Samples** (imports 60 multi-format documents). Try re-importing one file to demonstrate **SHA-256 duplicate detection**.
3. **Search Modes**: In **Search Engine**:
   - Single/multi-word: `inverted index` (show TF-IDF score + snippet + highlighting).
   - Exact phrase: `binary search tree` with `Exact Phrase` (explain KMP / Rabin-Karp).
   - Boolean with parentheses: `(java OR python) AND NOT legacy` (explain `CustomStack` Shunting-Yard + `CustomHashSet`).
   - Fuzzy: `algoritm` with `Fuzzy` (explain Levenshtein edit distance).
   - Wildcard: `norm*tion` with `Wildcard` (explain Trie DFS).
4. **DSA Proof**: Open **Index Manager**, click a term like `search`, and show live `PostingLinkedList` nodes and token positions.
5. **Benchmarks**: Open **Performance Analytics**, select `Synthetic 1,000 Documents`, run benchmarks, and discuss the Linear vs Inverted Index speedup and KMP vs Rabin-Karp timings.
6. **Persistence**: Show **Search History**, double-click an old query to re-run, toggle Light/Dark theme in **Settings**, create a SQLite backup, and restart to show full persistence.

## 11. College Viva Questions & Answers
1. **Why use an Inverted Index instead of scanning files linearly?**
   Scanning *N* documents of average length *L* takes *O(N * L)* per query. An Inverted Index maps each unique term to its posting list in *O(1)* average time via hashing, reducing lookup to posting list retrieval.
2. **Why store token positions in the posting list?**
   Storing positions enables exact phrase verification, proximity checks, and contextual debugging in the Index Manager.
3. **How does KMP avoid backtracking?**
   KMP precomputes the Longest Proper Prefix-Suffix (`LPS`) array in *O(m)* time. On a character mismatch at pattern index `j`, `j` jumps to `lps[j - 1]` while text pointer `i` never moves backward, giving *O(n + m)* worst-case time.
4. **How does Rabin-Karp handle hash collisions?**
   When the rolling hash of the current window equals the pattern's hash, Rabin-Karp performs an explicit character-by-character check to verify a true match and discard spurious hits.
5. **How are Boolean expressions with parentheses evaluated?**
   `BooleanExpressionEvaluator` converts infix tokens to Reverse Polish Notation (postfix) using Dijkstra's Shunting-Yard algorithm with a `CustomStack` (`NOT > AND > OR`), then evaluates RPN using `CustomHashSet` union, intersection, and difference.
6. **Why use a Min-Heap for Top-K results?**
   Maintaining a min-heap of size *K* finds the *K* highest-scoring documents among *N* hits in *O(N log K)* time and *O(K)* space instead of sorting all *N* results in *O(N log N)*.
7. **How does SQLite maintain index integrity on document deletion?**
   Foreign keys (`ON DELETE CASCADE`) delete all `postings` and `document_tags` for the deleted document inside an atomic transaction, followed by orphaned-term cleanup.
8. **How do you keep the Swing UI responsive during large imports or benchmarks?**
   Heavy I/O, extraction, indexing, and benchmarks execute on background threads via `SwingWorker`, while UI updates run strictly on the Event Dispatch Thread (EDT).
# Library activity and folder monitoring

In **Document Library**, use **Library actions** to mark favorites, compare two selected documents, inspect the recorded locations of identical imports, or open a document's containing folder. The collection selector shows favorites or recently opened originals. Similarity compares the sets of normalized words in the two documents.

Choose **Monitor a folder** to index a directory recursively. Use **Manage monitored folders** to pause, resume, rescan or forget it. Monitoring resumes after restart. File changes appear in the Index Manager logs. Removing a watched file from disk removes its library entry after reconciliation. Stopping monitoring keeps indexed documents.

The monitor reconciles at startup, after filesystem events, and every 60 seconds. Two matching file observations precede import. Override the interval and ignored folder names or extensions with Java system properties before the JAR argument, for example:

```sh
java -Dindexora.watch.intervalSeconds=120 "-Dindexora.watch.ignore=.git,target,node_modules,*.csv" -jar target/textsearch-1.0.jar
```
