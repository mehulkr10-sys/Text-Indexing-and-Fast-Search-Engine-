package com.textsearch.services;

import com.textsearch.controllers.BackendAppController;
import com.textsearch.models.*;
import java.nio.file.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class StopWordDefaultMigrationTest {
    @Test void refreshesOldDefaultIndexButKeepsSavedOptIn(@TempDir Path folder) throws Exception {
        for (boolean explicitPreference : new boolean[]{false, true}) {
            Path database = folder.resolve("legacy-" + explicitPreference + ".db");
            Path input = Files.writeString(folder.resolve("notes-" + explicitPreference + ".txt"), "the telescope alignment");
            try (var old = new BackendAppController(database)) {
                old.updateSettings(new AppSettings(false, SearchMode.ALL_WORDS, 100, 14, true, false, true), true);
                assertEquals(1, old.getDocumentService().importPaths(List.of(input), true).importedCount());
                assertTrue(old.getSearchEngine().getIndex().getPostings("the").isEmpty());
                old.getDatabaseManager().execute(connection -> {
                    try (var statement = connection.createStatement()) {
                        if (!explicitPreference) statement.executeUpdate(
                                "DELETE FROM application_settings WHERE setting_key='pipeline.remove_stopwords'");
                        statement.execute("PRAGMA user_version=4");
                    }
                    return null;
                });
            }
            try (var upgraded = new BackendAppController(database)) {
                assertEquals(explicitPreference, upgraded.getSettings().removeStopWords());
                var options = SearchQueryOptions.defaults("the", SearchMode.ALL_WORDS);
                assertEquals(explicitPreference ? 0 : 1, upgraded.getSearchService().executeSearch(options, false).totalMatches());
                assertEquals(1, upgraded.getDocumentService().getAllDocuments().size());
            }
        }
    }
}
