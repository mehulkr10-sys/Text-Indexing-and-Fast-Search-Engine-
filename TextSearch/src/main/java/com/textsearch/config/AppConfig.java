package com.textsearch.config;

import java.nio.file.Path;

/**
 * Central application paths and constants.
 */
public final class AppConfig {
    public static final String APP_NAME = "Indexora";
    public static final String APP_SUBTITLE = "Index smarter. Search faster.";
    public static final String AI_ASSISTANT_NAME = "Nexa";
    public static final String AI_ASSISTANT_TAGLINE = "Your intelligent document assistant.";
    public static final String APP_VERSION = "1.0.0";

    private static final Path WRITABLE_ROOT = writableRoot();
    public static final Path DATA_DIR = WRITABLE_ROOT.resolve("data");
    public static final Path DEFAULT_DB_PATH = DATA_DIR.resolve("search.db");
    public static final Path LOG_FILE_PATH = DATA_DIR.resolve("textsearch.log");
    public static final Path EXPORTS_DIR = WRITABLE_ROOT.resolve("exports");
    public static final Path BACKUPS_DIR = WRITABLE_ROOT.resolve("backups");
    public static final Path SAMPLES_DIR = Path.of("sample_documents");

    private AppConfig() {
    }

    private static Path writableRoot() {
        if (!Boolean.getBoolean("indexora.installed")) return Path.of("");
        String localAppData = System.getenv("LOCALAPPDATA");
        return localAppData == null || localAppData.isBlank()
                ? Path.of(System.getProperty("user.home"), ".indexora")
                : Path.of(localAppData, "Indexora");
    }
}
