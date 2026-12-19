package com.textsearch.services;

import com.textsearch.database.DatabaseManager;
import com.textsearch.utils.AppLogger;
import java.io.IOException;
import java.nio.file.*;
import java.sql.SQLException;
import java.util.*;
import java.util.concurrent.*;

/** Watch notifications supplement periodic reconciliation, including recovery after downtime. */
public final class FolderMonitor implements AutoCloseable {
    private record Stamp(long modified, long size) {}
    private final DatabaseManager db;
    private final BackendDocumentService documents;
    private final Runnable changed;
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread t = new Thread(task, "indexora-folder-monitor");
        t.setDaemon(true);
        return t;
    });
    private final WatchService watch;
    private final Map<Path, WatchKey> keys = new HashMap<>();
    private final Map<Path, Stamp> settling = new HashMap<>();
    private long nextScan;
    private volatile long scanSeconds = Math.max(5, Long.getLong("indexora.watch.intervalSeconds", 60L));
    private volatile Set<String> ignored = new HashSet<>(Arrays.asList(
            System.getProperty("indexora.watch.ignore", ".git,.idea,target,node_modules").toLowerCase(Locale.ROOT).split("\\s*,\\s*")));
    private volatile String status = "Idle";
    public String status() { return status; }

    public FolderMonitor(DatabaseManager db, BackendDocumentService documents, Runnable changed) throws IOException, SQLException {
        this.db = db;
        this.documents = documents;
        this.changed = changed;
        db.execute(c -> {
            try (var st = c.createStatement(); var rows = st.executeQuery(
                    "SELECT setting_key,setting_value FROM application_settings WHERE setting_key IN ('watch.interval','watch.ignore')")) {
                while (rows.next()) {
                    if ("watch.interval".equals(rows.getString(1))) {
                        try { scanSeconds = Math.max(5, Long.parseLong(rows.getString(2))); }
                        catch (NumberFormatException ignoredValue) { scanSeconds = 60; }
                    } else ignored = parseIgnore(rows.getString(2));
                }
            }
            return null;
        });
        watch = FileSystems.getDefault().newWatchService();
        worker.scheduleWithFixedDelay(this::tick, 1, 2, TimeUnit.SECONDS);
    }

    public Map<Path, Boolean> folders() throws SQLException {
        return db.execute(c -> {
            Map<Path, Boolean> result = new LinkedHashMap<>();
            try (var st = c.createStatement(); var rs = st.executeQuery("SELECT path, paused FROM watched_folders ORDER BY path")) {
                while (rs.next()) result.put(Path.of(rs.getString(1)), rs.getBoolean(2));
            }
            return result;
        });
    }

    public synchronized void configure(Path path, boolean paused) throws Exception {
        Path root = path.toRealPath();
        if (!Files.isDirectory(root)) throw new IOException("Select a directory.");
        for (Path existing : folders().keySet()) {
            if (!existing.equals(root) && (root.startsWith(existing) || existing.startsWith(root)))
                throw new IOException("This folder overlaps an existing monitored folder.");
        }
        db.execute(c -> {
            try (var st = c.prepareStatement("INSERT INTO watched_folders VALUES (?,?) ON CONFLICT(path) DO UPDATE SET paused=excluded.paused")) {
                st.setString(1, root.toString());
                st.setBoolean(2, paused);
                st.executeUpdate();
            }
            return null;
        });
        rescan();
    }

    public synchronized void forget(Path root) throws SQLException {
        db.execute(c -> {
            try (var st = c.prepareStatement("DELETE FROM watched_folders WHERE path=?")) {
                st.setString(1, root.toString());
                st.executeUpdate();
            }
            return null;
        });
        rescan();
    }

    public void rescan() { worker.execute(() -> nextScan = 0); }

    public long intervalSeconds() { return scanSeconds; }
    public String ignoredPatterns() { return String.join(",", new TreeSet<>(ignored)); }

    private static Set<String> parseIgnore(String patterns) {
        Set<String> values = new HashSet<>(Arrays.asList(patterns.toLowerCase(Locale.ROOT).trim().split("\\s*,\\s*")));
        values.remove("");
        return Set.copyOf(values);
    }

    public synchronized void preferences(long seconds, String patterns) throws SQLException {
        if (seconds < 5 || seconds > 86400) throw new IllegalArgumentException("Choose 5 to 86400 seconds.");
        db.executeInTransaction(c -> {
            try (var st = c.prepareStatement("INSERT OR REPLACE INTO application_settings(setting_key,setting_value) VALUES (?,?)")) {
                for (var entry : Map.of("watch.interval", Long.toString(seconds), "watch.ignore", patterns).entrySet()) {
                    st.setString(1, entry.getKey());
                    st.setString(2, entry.getValue());
                    st.addBatch();
                }
                st.executeBatch();
            }
            return null;
        });
        scanSeconds = seconds;
        ignored = parseIgnore(patterns);
        rescan();
    }

    private void tick() {
        try {
            boolean dirty = false;
            WatchKey key;
            while ((key = watch.poll()) != null) {
                key.pollEvents();
                key.reset();
                dirty = true;
            }
            if (!dirty && settling.isEmpty() && System.nanoTime() < nextScan) return;
            nextScan = System.nanoTime() + TimeUnit.SECONDS.toNanos(scanSeconds);
            reconcile();
        } catch (Exception ex) {
            status = "Scan failed: " + ex.getMessage();
            if (!worker.isShutdown()) AppLogger.warn(FolderMonitor.class, "Folder scan failed: " + ex.getMessage());
        }
    }

    synchronized void reconcile() throws Exception {
        Set<Path> activeDirs = new HashSet<>();
        Set<Path> candidates = new HashSet<>();
        for (var entry : folders().entrySet()) {
            Path root = entry.getKey();
            if (entry.getValue() || !Files.isDirectory(root)) continue;
            status = "Scanning " + root;
            Map<Path, Stamp> known = snapshots(root);
            try (var walk = Files.walk(root)) {
                var paths = walk.iterator();
                while (paths.hasNext()) {
                    if (Thread.currentThread().isInterrupted()) return;
                    Path path = paths.next();
                    if (Files.isSymbolicLink(path)) continue;
                    if (ignored(root.relativize(path))) continue;
                    if (Files.isDirectory(path)) {
                        activeDirs.add(path);
                        if (!keys.containsKey(path) || !keys.get(path).isValid()) {
                            keys.put(path, path.register(watch, StandardWatchEventKinds.ENTRY_CREATE,
                                    StandardWatchEventKinds.ENTRY_MODIFY, StandardWatchEventKinds.ENTRY_DELETE));
                        }
                    } else if (DocumentExtractor.isSupportedFile(path)) {
                        Stamp stamp = new Stamp(Files.getLastModifiedTime(path).toMillis(), Files.size(path));
                        if (stamp.equals(known.remove(path))) continue;
                        candidates.add(path);
                        if (!stamp.equals(settling.put(path, stamp))) continue;
                        var report = documents.importPaths(List.of(path), true);
                        if (report.duplicateCount() > 0 || report.failedCount() > 0) {
                            settling.remove(path);
                            continue;
                        }
                        if (report.failedCount() == 0 && stamp.size == Files.size(path)
                                && stamp.modified == Files.getLastModifiedTime(path).toMillis()) {
                            remember(root, path, stamp);
                            settling.remove(path);
                            if (report.importedCount() > 0) changed.run();
                        }
                    }
                }
            }
            for (Path missing : known.keySet()) {
                if (!Files.notExists(missing)) continue;
                documents.removeMissingPath(missing);
                db.executeInTransaction(c -> {
                    try (var st = c.prepareStatement("DELETE FROM watched_files WHERE path=?")) {
                        st.setString(1, missing.toString());
                        st.executeUpdate();
                    }
                    logChange(c, "WATCH_REMOVE", missing);
                    return null;
                });
                changed.run();
            }
        }
        settling.keySet().retainAll(candidates);
        keys.entrySet().removeIf(entry -> {
            if (activeDirs.contains(entry.getKey())) return false;
            entry.getValue().cancel();
            return true;
        });
        status = "Last scan finished at " + java.time.LocalTime.now().withNano(0);
    }

    private boolean ignored(Path relative) {
        for (Path component : relative) {
            String name = component.toString().toLowerCase(Locale.ROOT);
            if (ignored.contains(name)) return true;
            int dot = name.lastIndexOf('.');
            if (dot >= 0 && ignored.contains("*" + name.substring(dot))) return true;
        }
        return false;
    }

    private Map<Path, Stamp> snapshots(Path root) throws SQLException {
        return db.execute(c -> {
            Map<Path, Stamp> result = new HashMap<>();
            try (var st = c.prepareStatement("SELECT path,modified,size FROM watched_files WHERE root=?")) {
                st.setString(1, root.toString());
                try (var rs = st.executeQuery()) {
                    while (rs.next()) result.put(Path.of(rs.getString(1)), new Stamp(rs.getLong(2), rs.getLong(3)));
                }
            }
            return result;
        });
    }

    private void remember(Path root, Path path, Stamp stamp) throws SQLException {
        db.executeInTransaction(c -> {
            try (var st = c.prepareStatement("INSERT OR REPLACE INTO watched_files(path,root,modified,size) VALUES (?,?,?,?)")) {
                st.setString(1, path.toString());
                st.setString(2, root.toString());
                st.setLong(3, stamp.modified);
                st.setLong(4, stamp.size);
                st.executeUpdate();
            }
            logChange(c, "WATCH_INDEX", path);
            return null;
        });
    }

    private void logChange(java.sql.Connection c, String action, Path path) throws SQLException {
        try (var st = c.prepareStatement("INSERT INTO indexing_logs(action,document_count,status,details) VALUES (?,1,'SUCCESS',?)")) {
            st.setString(1, action);
            st.setString(2, path.toString());
            st.executeUpdate();
        }
    }

    public void close() throws IOException {
        worker.shutdownNow();
        watch.close();
        synchronized (this) { keys.clear(); }
    }
}
