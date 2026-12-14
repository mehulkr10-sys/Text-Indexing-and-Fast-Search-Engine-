package com.textsearch.models;

/**
 * Persistent application preferences.
 */
public record AppSettings(
        boolean darkTheme,
        SearchMode defaultSearchMode,
        int maxSearchResults,
        int fontSize,
        boolean removeStopWords,
        boolean enableStemming,
        boolean autoIndexOnImport
) {
    public static AppSettings defaults() {
        return new AppSettings(false, SearchMode.ALL_WORDS, 100, 14, false, false, true);
    }
}
