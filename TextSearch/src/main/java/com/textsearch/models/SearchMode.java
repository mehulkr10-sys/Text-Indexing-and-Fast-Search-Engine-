package com.textsearch.models;

/**
 * Supported search execution modes.
 */
public enum SearchMode {
    ALL_WORDS("All Words"),
    ANY_WORD("Any Word"),
    EXACT_PHRASE("Exact Phrase"),
    BOOLEAN("Boolean"),
    PREFIX("Prefix"),
    FUZZY("Fuzzy"),
    WILDCARD("Wildcard");

    private final String displayName;

    SearchMode(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static SearchMode fromString(String value) {
        if (value == null) {
            return ALL_WORDS;
        }
        String norm = value.trim();
        for (SearchMode m : values()) {
            if (m.displayName.equalsIgnoreCase(norm) || m.name().equalsIgnoreCase(norm)) {
                return m;
            }
        }
        return ALL_WORDS;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
