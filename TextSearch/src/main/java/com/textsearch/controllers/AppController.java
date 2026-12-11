package com.textsearch.controllers;

import com.textsearch.config.AppConfig;
import com.textsearch.config.ThemeManager;
import com.textsearch.database.DatabaseManager;
import com.textsearch.engine.SearchEngine;
import com.textsearch.models.AppSettings;
import com.textsearch.repositories.*;
import com.textsearch.services.*;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Central MVC application controller wiring Database, Repositories, SearchEngine, and Services,
 * and broadcasting state change notifications to registered UI views.
 */
public class AppController implements AutoCloseable {
    public interface DataChangeListener {
        void onDataChanged();
    }

    private final DatabaseManager databaseManager;
    private final DocumentRepository documentRepository;
    private final IndexRepository indexRepository;
    private final SearchHistoryRepository searchHistoryRepository;
    private final SettingsRepository settingsRepository;
    private final AnalyticsRepository analyticsRepository;

    private final SearchEngine searchEngine;
    private final DocumentService documentService;
    private final IndexService indexService;
    private final SearchService searchService;
    private final BenchmarkService benchmarkService;
    private final BackupService backupService;
    private final FolderMonitor folderMonitor;

    private AppSettings currentSettings;
    private final List<DataChangeListener> listeners = new CopyOnWriteArrayList<>();

    public AppController() throws SQLException, IOException {
        this(AppConfig.DEFAULT_DB_PATH);
    }

    public AppController(Path dbPath) throws SQLException, IOException {
        this.databaseManager = new DatabaseManager(dbPath);
        this.documentRepository = new DocumentRepository(databaseManager);
        this.indexRepository = new IndexRepository(databaseManager);
        this.searchHistoryRepository = new SearchHistoryRepository(databaseManager);
        this.settingsRepository = new SettingsRepository(databaseManager);
        this.analyticsRepository = new AnalyticsRepository(databaseManager);

        this.currentSettings = settingsRepository.load();
        this.searchEngine = new SearchEngine();
        this.searchEngine.getPreprocessor().setRemoveStopWords(currentSettings.removeStopWords());
        this.searchEngine.getPreprocessor().setEnableStemming(currentSettings.enableStemming());

        this.documentService = new DocumentService(documentRepository, indexRepository, analyticsRepository, searchEngine);
        this.indexService = new IndexService(databaseManager, documentRepository, indexRepository, analyticsRepository, searchEngine);
        this.searchService = new SearchService(searchEngine, searchHistoryRepository);
        this.benchmarkService = new BenchmarkService(searchEngine);
        this.backupService = new BackupService(databaseManager);

        this.indexService.initializeOnStartup();
        this.folderMonitor = new FolderMonitor(databaseManager, documentService, this::notifyDataChanged);
    }

    public void addDataChangeListener(DataChangeListener listener) {
        listeners.add(listener);
    }

    public void notifyDataChanged() {
        for (DataChangeListener l : listeners) {
            l.onDataChanged();
        }
    }

    public AppSettings getSettings() {
        return currentSettings;
    }

    public void updateSettings(AppSettings newSettings, boolean rebuildIndexIfPipelineChanged) throws SQLException {
        boolean pipelineChanged = currentSettings.removeStopWords() != newSettings.removeStopWords()
                || currentSettings.enableStemming() != newSettings.enableStemming();
        boolean themeChanged = currentSettings.darkTheme() != newSettings.darkTheme()
                || currentSettings.fontSize() != newSettings.fontSize();

        settingsRepository.save(newSettings);
        this.currentSettings = newSettings;
        searchEngine.getPreprocessor().setRemoveStopWords(newSettings.removeStopWords());
        searchEngine.getPreprocessor().setEnableStemming(newSettings.enableStemming());

        if (themeChanged) {
            ThemeManager.applyTheme(newSettings.darkTheme(), newSettings.fontSize());
        }
        if (pipelineChanged && rebuildIndexIfPipelineChanged) {
            indexService.rebuildFullIndex();
        }
        notifyDataChanged();
    }

    public void resetSettings() throws SQLException {
        AppSettings defaults = settingsRepository.resetToDefaults();
        updateSettings(defaults, true);
    }

    public boolean shouldAutoImportSamples() {
        try {
            return !settingsRepository.isSampleCorpusInitialized();
        } catch (SQLException e) {
            return false;
        }
    }

    public void markSampleCorpusInitialized() {
        try {
            settingsRepository.setSampleCorpusInitialized(true);
        } catch (SQLException ignored) {
        }
    }

    public DatabaseManager getDatabaseManager() {
        return databaseManager;
    }

    public SearchEngine getSearchEngine() {
        return searchEngine;
    }

    public DocumentService getDocumentService() {
        return documentService;
    }

    public IndexService getIndexService() {
        return indexService;
    }

    public SearchService getSearchService() {
        return searchService;
    }

    public BenchmarkService getBenchmarkService() {
        return benchmarkService;
    }

    public BackupService getBackupService() {
        return backupService;
    }

    public FolderMonitor getFolderMonitor() { return folderMonitor; }

    @Override
    public void close() throws SQLException {
        try {
            folderMonitor.close();
        } catch (IOException ex) {
            throw new SQLException("Could not close folder monitor", ex);
        } finally {
            databaseManager.close();
        }
    }
}
