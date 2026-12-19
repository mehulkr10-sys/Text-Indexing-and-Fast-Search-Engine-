# TextSearch Test & Verification Report

## 1. Environment
- **OS**: Windows 11 (`amd64`)
- **JDK**: Eclipse Adoptium OpenJDK `21.0.13.1+2-LTS` (compiled with Maven compiler release `17`)
- **Build Tool**: Apache Maven `3.10.2`
- **Test Framework**: JUnit Jupiter `5.11.4` via `maven-surefire-plugin:3.5.2`

---

## 2. Automated JUnit 5 Test Results

Command executed:
```powershell
mvn -o clean package "-Daether.syncContext.named.factory=noop"
```
*(Online `mvn clean test` was also executed first to cache all Maven dependencies.)*

### Summary
- **Total Tests Run**: `18`
- **Failures**: `0`
- **Errors**: `0`
- **Skipped**: `0`
- **Build Status**: `BUILD SUCCESS`

### Test Suite Breakdown

| Test Class | Tests Run | Failures | Errors | Skipped | Elapsed | Coverage |
|---|---:|---:|---:|---:|---:|---|
| `com.textsearch.algorithms.AlgorithmsTest` | 10 | 0 | 0 | 0 | 0.267 s | `CustomHashMap`, `CustomHashSet`, `PostingLinkedList`, `InvertedIndex`, `Trie` (prefix + wildcards), `KMPMatcher`, `RabinKarpMatcher`, `LevenshteinDistance`, `MergeSort`, `QuickSort`, `MinHeap`, `BooleanExpressionEvaluator` (`AND`/`OR`/`NOT`/parentheses/precedence), `TfIdfCalculator` |
| `com.textsearch.database.DatabaseAndPersistenceTest` | 2 | 0 | 0 | 0 | 1.034 s | SQLite schema creation, `PRAGMA foreign_keys=ON`, document deletion cascade & orphan cleanup, settings/history/analytics persistence, backup & restore, legacy database migration preserving old `documents` and `history` rows |
| `com.textsearch.engine.SearchEngineTest` | 4 | 0 | 0 | 0 | 1.895 s | All 7 search modes (`All Words`, `Any Word`, `Exact Phrase` via KMP & Rabin-Karp, `Boolean`, `Prefix`, `Fuzzy`, `Wildcard`), empty queries, malformed Boolean syntax, NFKC Unicode normalization, document removal consistency, 1,000-document synthetic collection |
| `com.textsearch.services.DocumentServiceAndBenchmarkTest` | 1 | 0 | 0 | 0 | 6.503 s | Multi-format extraction (`TXT`, `MD`, `HTML`, PDF via PDFBox, DOCX via POI), SHA-256 duplicate rejection, empty/unsupported file handling, HTML `<script>` stripping, 100-doc benchmark suite |
| `com.textsearch.services.SampleCorpusIntegrationTest` | 1 | 0 | 0 | 0 | 1.424 s | Full `sample_documents/` import (60 files), index integrity verification, Boolean & Exact Phrase search, CSV exports (results, history, index stats), settings persistence across `BackendAppController` restart |

---

## 3. Build & Packaging Verification
- **Shaded Executable Fat JAR**: `P:\PBL\TextSearch_Desktop_Project\TextSearch\target\textsearch-1.0.jar` (`41,399,779` bytes)
- Includes FlatLaf `3.5.4`, FlatLaf Extras `3.5.4`, SQLite JDBC `3.47.2.0`, Apache PDFBox `3.0.3`, Apache POI `5.3.0`, Jsoup `1.18.3`, JFreeChart `1.5.5`, and SLF4J `2.0.16`.

---

## 4. Runtime Launch Smoke Test
- Launched `java -jar target\textsearch-1.0.jar` directly on Windows.
- Verified process remained alive without exceptions (`ProcessAliveAfter4s=True`), `stderr` remained `0` bytes, `data\search.db` initialized cleanly, and `data\textsearch.log.0` recorded `Initialized SQLite database at P:\PBL\TextSearch_Desktop_Project\TextSearch\data\search.db`.
- Note: Interactive visual clicking across all 8 Swing panels in a live display session was not automated via a UI robot; all underlying controllers, services, database paths, search modes, and benchmark pipelines were exercised via JUnit 5 tests and the startup smoke test.
