package com.textsearch.services;

import com.textsearch.controllers.AppController;
import com.textsearch.repositories.DocumentActivityRepository;
import java.nio.file.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class LibraryActivityTest {
    @TempDir Path temp;

    @Test void recursiveIndexAndFavoritesSurviveRestartAndPause() throws Exception {
        Path root = Files.createDirectory(temp.resolve("notes"));
        Path nested = Files.createDirectory(root.resolve("lectures"));
        Path file = Files.writeString(nested.resolve("memory.txt"), "Paging lecture");
        Path database = temp.resolve("db.sqlite");
        long id;
        try (var app = new AppController(database)) {
            var monitor = app.getFolderMonitor();
            monitor.configure(root, false);
            monitor.reconcile();
            monitor.reconcile();
            var doc = app.getDocumentService().getAllDocuments().get(0);
            id = doc.id();
            var activity = new DocumentActivityRepository(app.getDatabaseManager());
            activity.favorite(List.of(id), true);
            activity.opened(id);
            monitor.configure(root, true);
        }
        try (var app = new AppController(database)) {
            var monitor = app.getFolderMonitor();
            var activity = new DocumentActivityRepository(app.getDatabaseManager());
            assertTrue(activity.load().get(id).favorite());
            assertEquals(1, activity.load().get(id).openCount());
            Files.writeString(file, "Updated lecture on virtual memory");
            monitor.reconcile();
            assertEquals("Paging lecture", app.getDocumentService().getAllDocuments().get(0).body());
            monitor.configure(root, false);
            monitor.reconcile();
            monitor.reconcile();
            assertEquals("Updated lecture on virtual memory", app.getDocumentService().getAllDocuments().get(0).body());
            Files.delete(file);
            monitor.reconcile();
            assertTrue(app.getDocumentService().getAllDocuments().isEmpty());
            assertTrue(activity.load().isEmpty());
        }
    }
}
