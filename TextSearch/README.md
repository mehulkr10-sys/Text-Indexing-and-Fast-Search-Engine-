# TextSearch – Text Indexing and Fast Search Engine

A desktop document indexing and fast full-text search engine built in **Java (17/21)** using **Java Swing + FlatLaf**, **SQLite**, **Apache PDFBox**, **Apache POI**, **Jsoup**, **JFreeChart**, and custom **Data Structures & Algorithms** implementations in a modular **MVC architecture**.

---

## Key Features

- **Modern Collapsible Desktop UI**: FlatLaf Dark & Light themes, vector Graphics2D icons, rounded cards, responsive split panes, non-blocking `SwingWorker` background tasks, progress indicator, toast notifications, and keyboard shortcuts (`Ctrl+1..8`, `Ctrl+F`, `Ctrl+O`, `Ctrl+B`, `F5`).
- **8 Navigation Pages**:
  1. **Dashboard**: Live corpus KPIs, indexing status, JFreeChart file-type & search-activity charts, recent documents, recent queries, and top searched keywords.
  2. **Search Engine**: 7 search modes (`All Words`, `Any Word`, `Exact Phrase`, `Boolean`, `Prefix`, `Fuzzy`, `Wildcard`), real-time Trie + history autocomplete, spelling suggestions, multi-field filters, sorting (`Merge Sort` / `Quick Sort`, `MinHeap` Top-K), pagination, keyword highlighting, and CSV export.
  3. **Document Library**: Multi-format import (`TXT`, `PDF`, `DOCX`, `CSV`, `MD`, `HTML`), drag-and-drop files/folders, folder import, SHA-256 duplicate detection, metadata/tag editing, rename, delete/bulk delete, individual/full reindex, and open original file.
  4. **Index Manager**: Live vocabulary & `PostingLinkedList` node inspector (Doc ID, frequency, word positions), integrity checks, recovery, indexing logs, and CSV export.
  5. **Search History**: Persistent query log with timestamps, result counts, execution latency, filtering, double-click repeat search, delete/clear, and CSV export.
  6. **Performance Analytics**: Genuine warm-up + multi-iteration benchmarks comparing equivalent algorithms (`Linear Search` vs `Inverted Index`, `KMP` vs `Rabin-Karp`, `Trie` vs `Linear Vocabulary Scan`, `Merge Sort` vs `Quick Sort`) on active or synthetic datasets (`100`, `500`, `1,000`, `5,000` documents) with JFreeChart visualizations.
  7. **Settings**: Theme & font scaling, default search mode, max results, configurable stop-word removal, optional suffix stemming, auto-indexing toggle, SQLite backup & restore, and settings reset.
  8. **About**: Architecture summary, DSA complexity matrix, shortcuts, and format limitations.

---

## Technology Stack

- **Language**: Java 17+ (tested on JDK 21)
- **UI**: Java Swing + FlatLaf 3.5.4 + JFreeChart 1.5.5
- **Database**: SQLite (`sqlite-jdbc` 3.47.2.0) with WAL mode, foreign keys, transactions, and schema migrations
- **Extractors**: Apache PDFBox 3.0.3 (`PDF`), Apache POI 5.3.0 (`DOCX`), Jsoup 1.18.3 (`HTML`), UTF-8/ISO-8859-1 (`TXT`, `CSV`, `MD`)
- **Build & Testing**: Maven 3.9+ (`maven-shade-plugin`) & JUnit 5

---

## Setup & Launch (Windows)

1. Install **JDK 17 or 21** and **Apache Maven 3.9+** and ensure `java` and `mvn` are on `PATH`.
2. Verify tools:
   ```powershell
   java -version
   mvn -version
   ```
3. Build and test (requires internet on the first run to cache Maven dependencies; offline thereafter):
   ```powershell
   mvn clean test
   mvn clean package
   ```
   Or double-click `build.bat`.
4. Launch the executable fat JAR:
   ```powershell
   java -jar target\textsearch-1.0.jar
   ```
   Or double-click `run.bat`.

---

## Documentation

- [PROJECT_GUIDE.md](file:///P:/PBL/TextSearch_Desktop_Project/TextSearch/PROJECT_GUIDE.md) — Architecture, SQLite schema, ER diagram, user manual, viva Q&A, and demo guide.
- [ALGORITHMS.md](file:///PBL/TextSearch_Desktop_Project/TextSearch/ALGORITHMS.md) — Pseudocode, time/space complexities, and integration map of all implemented DSA classes.
- [TEST_REPORT.md](file:///P:/PBL/TextSearch_Desktop_Project/TextSearch/TEST_REPORT.md) — Automated JUnit 5 test results and verification summary.
