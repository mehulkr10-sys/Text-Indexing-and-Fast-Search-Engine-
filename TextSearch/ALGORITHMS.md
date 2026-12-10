# Data Structures and Algorithms in TextSearch

This document details every custom data structure and algorithm implemented in `com.textsearch.algorithms` and `com.textsearch.engine`, including pseudocode, complexity analysis, and where each is actively used in the application.

---

## 1. CustomHashMap (`CustomHashMap.java`)
- **Purpose**: Hash-based dictionary lookup for the inverted index (`term -> PostingLinkedList`), document metadata (`docId -> DocumentRecord`), token counts, and score bonuses.
- **Implementation**: Separate chaining bucket array (power-of-2 capacity, 0.75 load factor threshold, bit-spread hashing, automatic 2x resizing).
- **Complexity**:
  - Lookup / Insert / Delete: **O(1)** average, **O(n)** worst-case
  - Space: **O(n + capacity)**
- **Pseudocode**:
```text
PUT(key, value):
  if size + 1 > threshold: RESIZE(2 * capacity)
  idx = (hash(key) ^ (hash(key) >>> 16)) & (capacity - 1)
  for node in buckets[idx]:
    if node.key == key: node.value = value; return old
  buckets[idx] = Node(key, value, buckets[idx])
  size++
```

---

## 2. CustomHashSet (`CustomHashSet.java`)
- **Purpose**: Algebraic set operations (`union`, `intersection`, `difference`) for Boolean query evaluation and candidate document filtering.
- **Complexity**:
  - `add / contains / remove`: **O(1)** average
  - `union(A, B)`: **O(|A| + |B|)**
  - `intersection(A, B)`: **O(min(|A|, |B|))**
  - `difference(A, B)`: **O(|A|)**

---

## 3. PostingLinkedList (`PostingLinkedList.java`)
- **Purpose**: Stores the posting list of each indexed term as a singly linked list sorted by ascending `documentId`. Each node stores `(documentId, frequency, positions[])`.
- **Complexity**:
  - `addOccurrence / insertPosting / removeDocument / find`: **O(P)** where *P* is posting list length
  - Space: **O(P + total token positions)**
- **Pseudocode**:
```text
ADD_OCCURRENCE(docId, position):
  prev = null; cur = head
  while cur != null and cur.docId < docId:
    prev = cur; cur = cur.next
  if cur != null and cur.docId == docId:
    cur.freq++; cur.positions.append(position)
  else:
    node = PostingNode(docId, 1, [position], cur)
    attach node after prev (or as head)
```

---

## 4. InvertedIndex (`InvertedIndex.java`)
- **Purpose**: Core retrieval structure mapping normalized terms to `PostingLinkedList` instances while tracking per-document token counts and unique terms for incremental removal.
- **Complexity**:
  - `addDocument(D tokens)`: **O(D * P_avg)**
  - `removeDocument(docId)`: **O(T_doc * P_avg)**
  - `getPostingList(term)`: **O(1)** average

---

## 5. Trie (`Trie.java`)
- **Purpose**: Prefix search mode, real-time autocomplete suggestions ranked by corpus frequency, and wildcard pattern matching (`*` and `?`).
- **Complexity**:
  - `insert / contains / startsWith`: **O(L)** where *L* is word length
  - `suggest(prefix, k)`: **O(L + M log M)** where *M* is collected candidates in prefix subtree
  - Space: **O(total characters across distinct terms)**

---

## 6. Knuth-Morris-Pratt (`KMPMatcher.java`)
- **Purpose**: Exact phrase search (`Exact Phrase` mode), snippet anchoring, and preview highlighting without backtracking in the text.
- **Complexity**:
  - Preprocessing (`computeLpsArray`): **O(m)**
  - Search (`findAll`): **O(n + m)**
  - Space: **O(m)** for the LPS array
- **Pseudocode**:
```text
COMPUTE_LPS(P):
  lps[0] = 0; len = 0; i = 1
  while i < m:
    if P[i] == P[len]: lps[i++] = ++len
    else if len != 0: len = lps[len - 1]
    else: lps[i++] = 0

KMP_SEARCH(T, P):
  lps = COMPUTE_LPS(P); i = 0; j = 0
  while i < n:
    if T[i] == P[j]:
      i++; j++
      if j == m: record (i - j); j = lps[j - 1]
    else if j != 0: j = lps[j - 1]
    else: i++
```

---

## 7. Rabin-Karp (`RabinKarpMatcher.java`)
- **Purpose**: Rolling-hash exact phrase matching (selectable in Search Engine and compared against KMP in Performance Analytics).
- **Complexity**:
  - Average: **O(n + m)**; Worst-case (all windows collide): **O(n * m)**
  - Space: **O(1)** auxiliary
- **Pseudocode**:
```text
RABIN_KARP(T, P):
  compute hash(P) and hash(T[0..m-1]) mod MOD
  for i = 0 to n - m:
    if patternHash == windowHash and exactMatch(T, P, i):
      record i
    if i < n - m:
      windowHash = ((windowHash - T[i]*BASE^(m-1)) * BASE + T[i+m]) mod MOD
```

---

## 8. Levenshtein Distance (`LevenshteinDistance.java`)
- **Purpose**: Dynamic programming edit distance for `Fuzzy` search mode and "Did you mean..." spelling correction suggestions.
- **Complexity**:
  - Time: **O(|a| * |b|)**
  - Space: **O(min(|a|, |b|))** using two rolling 1D DP rows

---

## 9. TF-IDF Calculator (`TfIdfCalculator.java`)
- **Purpose**: Computes relevance scores combining log-normalized term frequency, smoothed inverse document frequency, and gentle document-length normalization.
- **Formula**:
  - `TF(t, d) = 1 + ln(freq(t, d))` (for `freq > 0`)
  - `IDF(t, D) = ln(1 + N / (1 + df(t)))`
  - `Score(q, d) = (sum TF * IDF) / sqrt(max(1, log10(10 + tokenCount(d))))`

---

## 10. Merge Sort (`MergeSort.java`) & Quick Sort (`QuickSort.java`)
- **Merge Sort**: Top-down stable divide-and-conquer sort. Time **O(n log n)** worst-case, Space **O(n)**.
- **Quick Sort**: In-place partitioning with median-of-three pivot selection, insertion sort cutoff (`<= 12`), and smaller-partition-first recursion. Time **O(n log n)** average (**O(n^2)** worst-case), Space **O(log n)** stack.

---

## 11. MinHeap (`MinHeap.java`)
- **Purpose**: Binary min-heap priority queue extracting the Top-K highest-scoring search hits when `totalMatches > maxResults`.
- **Complexity**: Time **O(N log K)**, Space **O(K)**.

---

## 12. Boolean Expression Evaluator & CustomStack (`BooleanExpressionEvaluator.java`, `CustomStack.java`)
- **Purpose**: Parses and evaluates Boolean queries with `AND`, `OR`, `NOT`, nested parentheses `(...)`, and implicit `AND`.
- **Precedence**: `NOT` (unary, 3) > `AND` (2) > `OR` (1).
- **Algorithm**: Shunting-Yard infix-to-postfix conversion using `CustomStack<Token>`, followed by postfix evaluation using `CustomStack<CustomHashSet<Long>>`.
- **Complexity**: Time **O(T + K * |D_avg|)**, Space **O(T + |U|)**.
