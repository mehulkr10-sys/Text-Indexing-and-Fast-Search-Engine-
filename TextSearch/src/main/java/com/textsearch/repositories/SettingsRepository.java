package com.textsearch.repositories;

import com.textsearch.database.DatabaseManager;
import com.textsearch.models.AppSettings;
import com.textsearch.models.SearchMode;

import java.sql.*;
import java.util.HashMap;
import java.util.Map;

/**
 * Persists user preferences in the {@code application_settings} table.
 */
public class SettingsRepository {
    private static final String KEY_DARK_THEME = "ui.dark_theme";
    private static final String KEY_DEFAULT_MODE = "search.default_mode";
    private static final String KEY_MAX_RESULTS = "search.max_results";
    private static final String KEY_FONT_SIZE = "ui.font_size";
    private static final String KEY_REMOVE_STOPWORDS = "pipeline.remove_stopwords";
    private static final String KEY_ENABLE_STEMMING = "pipeline.enable_stemming";
    private static final String KEY_AUTO_INDEX = "pipeline.auto_index";
    private static final String KEY_SAMPLE_INITIALIZED = "sample_corpus.initialized";

    private final DatabaseManager db;

    public SettingsRepository(DatabaseManager db) {
        this.db = db;
    }

    public AppSettings load() throws SQLException {
        return db.execute(conn -> {
            Map<String, String> map = new HashMap<>();
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT setting_key, setting_value FROM application_settings")) {
                while (rs.next()) {
                    map.put(rs.getString(1), rs.getString(2));
                }
            }
            AppSettings d = AppSettings.defaults();
            boolean dark = Boolean.parseBoolean(map.getOrDefault(KEY_DARK_THEME, String.valueOf(d.darkTheme())));
            SearchMode mode = SearchMode.fromString(map.getOrDefault(KEY_DEFAULT_MODE, d.defaultSearchMode().getDisplayName()));
            int maxResults = parseInt(map.get(KEY_MAX_RESULTS), d.maxSearchResults(), 10, 5000);
            int fontSize = parseInt(map.get(KEY_FONT_SIZE), d.fontSize(), 11, 22);
            boolean stopWords = Boolean.parseBoolean(map.getOrDefault(KEY_REMOVE_STOPWORDS, String.valueOf(d.removeStopWords())));
            boolean stemming = Boolean.parseBoolean(map.getOrDefault(KEY_ENABLE_STEMMING, String.valueOf(d.enableStemming())));
            boolean autoIndex = Boolean.parseBoolean(map.getOrDefault(KEY_AUTO_INDEX, String.valueOf(d.autoIndexOnImport())));
            return new AppSettings(dark, mode, maxResults, fontSize, stopWords, stemming, autoIndex);
        });
    }

    public void save(AppSettings s) throws SQLException {
        db.executeInTransaction(conn -> {
            String sql = """
                    INSERT INTO application_settings(setting_key, setting_value, updated_at)
                    VALUES(?, ?, CURRENT_TIMESTAMP)
                    ON CONFLICT(setting_key) DO UPDATE SET
                        setting_value = excluded.setting_value,
                        updated_at = CURRENT_TIMESTAMP
                    """;
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                putBatch(ps, KEY_DARK_THEME, String.valueOf(s.darkTheme()));
                putBatch(ps, KEY_DEFAULT_MODE, s.defaultSearchMode().getDisplayName());
                putBatch(ps, KEY_MAX_RESULTS, String.valueOf(s.maxSearchResults()));
                putBatch(ps, KEY_FONT_SIZE, String.valueOf(s.fontSize()));
                putBatch(ps, KEY_REMOVE_STOPWORDS, String.valueOf(s.removeStopWords()));
                putBatch(ps, KEY_ENABLE_STEMMING, String.valueOf(s.enableStemming()));
                putBatch(ps, KEY_AUTO_INDEX, String.valueOf(s.autoIndexOnImport()));
                ps.executeBatch();
            }
            return null;
        });
    }

    public AppSettings resetToDefaults() throws SQLException {
        AppSettings defaults = AppSettings.defaults();
        save(defaults);
        return defaults;
    }

    public boolean isSampleCorpusInitialized() throws SQLException {
        return db.execute(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT setting_value FROM application_settings WHERE setting_key = ?")) {
                ps.setString(1, KEY_SAMPLE_INITIALIZED);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() && Boolean.parseBoolean(rs.getString(1));
                }
            }
        });
    }

    public void setSampleCorpusInitialized(boolean initialized) throws SQLException {
        db.executeInTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("""
                    INSERT INTO application_settings(setting_key, setting_value, updated_at)
                    VALUES(?, ?, CURRENT_TIMESTAMP)
                    ON CONFLICT(setting_key) DO UPDATE SET
                        setting_value = excluded.setting_value,
                        updated_at = CURRENT_TIMESTAMP
                    """)) {
                ps.setString(1, KEY_SAMPLE_INITIALIZED);
                ps.setString(2, String.valueOf(initialized));
                ps.executeUpdate();
            }
            return null;
        });
    }

    private void putBatch(PreparedStatement ps, String key, String value) throws SQLException {
        ps.setString(1, key);
        ps.setString(2, value);
        ps.addBatch();
    }

    private int parseInt(String val, int fallback, int min, int max) {
        if (val == null) {
            return fallback;
        }
        try {
            return Math.max(min, Math.min(max, Integer.parseInt(val.trim())));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
