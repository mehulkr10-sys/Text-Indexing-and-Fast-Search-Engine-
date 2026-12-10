package com.textsearch.models;

/**
 * Search query configuration including filters, sorting, pagination, and algorithm selection.
 */
public record SearchQueryOptions(
        String query,
        SearchMode mode,
        String fileTypeFilter,
        String documentNameFilter,
        String dateFromFilter,
        String dateToFilter,
        Long targetDocumentId,
        SortField sortField,
        boolean sortAscending,
        SortAlgorithm sortAlgorithm,
        boolean useRabinKarpForPhrase,
        int fuzzyMaxDistance,
        int page,
        int pageSize,
        int maxResults
) {
    public enum SortField {
        RELEVANCE("Relevance"),
        FILENAME("Filename"),
        DATE("Upload Date"),
        FREQUENCY("Keyword Frequency");

        private final String label;

        SortField(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public enum SortAlgorithm {
        MERGE_SORT("Merge Sort"),
        QUICK_SORT("Quick Sort");

        private final String label;

        SortAlgorithm(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public static SearchQueryOptions defaults(String query, SearchMode mode) {
        return new SearchQueryOptions(
                query, mode, "All", "", "", "", null,
                SortField.RELEVANCE, false, SortAlgorithm.MERGE_SORT,
                false, 2, 1, 20, 100
        );
    }
}
