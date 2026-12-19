package com.textsearch.ui;

import com.textsearch.config.AppConfig;
import com.textsearch.config.ThemeManager;
import com.textsearch.controllers.BackendAppController;
import com.textsearch.models.AppSettings;
import com.textsearch.models.SearchMode;
import com.textsearch.services.BackendDocumentService;
import com.textsearch.ui.components.IconFactory;
import com.textsearch.ui.components.SidebarNav;
import com.textsearch.ui.components.ToastNotification;
import com.textsearch.ui.pages.*;
import com.textsearch.utils.AppLogger;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Primary application window with collapsible sidebar, 8 navigation pages,
 * keyboard shortcuts, background task progress bar, and toast notifications.
 */
public class FrontendMainWindow extends JFrame {
    private final BackendAppController controller;
    private final SidebarNav sidebar;
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel pagesPanel = new JPanel(cardLayout);
    private final Map<String, FrontendRefreshablePage> pageMap = new LinkedHashMap<>();

    private final JLabel statusLabel = new JLabel("Ready");
    private final JProgressBar progressBar = new JProgressBar();
    private final JButton themeToggleBtn = new JButton();

    private FrontendDashboardPage dashboardPage;
    private FrontendSearchPage searchPage;
    private com.textsearch.services.BackendBrowserServer browser;
    private FrontendNexaWorkspace aiWorkspace;
    private FrontendWebSearchPage webSearchPage;
    public FrontendNexaWorkspace aiWorkspace() { return aiWorkspace; }
    public FrontendWebSearchPage webSearchPage() { return webSearchPage; }
    private String currentPageKey = "Dashboard";

    public FrontendMainWindow(BackendAppController controller) {
        super(AppConfig.APP_NAME + " — " + AppConfig.APP_SUBTITLE);
        this.controller = controller;

        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setSize(1280, 800);
        setMinimumSize(new Dimension(960, 640));
        setLocationRelativeTo(null);

        SidebarNav.NavItem[] navItems = {
                new SidebarNav.NavItem("Dashboard", "Dashboard", IconFactory.Kind.DASHBOARD, "Ctrl+1"),
                new SidebarNav.NavItem("Search", "Search Engine", IconFactory.Kind.SEARCH, "Ctrl+2"),
                new SidebarNav.NavItem("Library", "Document Library", IconFactory.Kind.LIBRARY, "Ctrl+3"),
                new SidebarNav.NavItem("Index", "Index Manager", IconFactory.Kind.INDEX, "Ctrl+4"),
                new SidebarNav.NavItem("History", "Search History", IconFactory.Kind.HISTORY, "Ctrl+5"),
                new SidebarNav.NavItem("Analytics", "Analytics", IconFactory.Kind.ANALYTICS, "Ctrl+6"),
                new SidebarNav.NavItem("Settings", "Settings", IconFactory.Kind.SETTINGS, "Ctrl+7"),
                new SidebarNav.NavItem("About", "About", IconFactory.Kind.ABOUT, "Ctrl+8"),
                new SidebarNav.NavItem("AI", "Nexa Assistant", IconFactory.Kind.SEARCH, ""),
                new SidebarNav.NavItem("Graph", "Knowledge Graph", IconFactory.Kind.INDEX, ""),
                new SidebarNav.NavItem("Web", "Web Search", IconFactory.Kind.SEARCH, "")
        };

        sidebar = new SidebarNav(navItems, this::navigateTo);
        initPages();

        JPanel root = new JPanel(new BorderLayout());
        pagesPanel.setOpaque(false);

        root.add(sidebar, BorderLayout.WEST);
        root.add(pagesPanel, BorderLayout.CENTER);
        root.add(buildStatusBar(), BorderLayout.SOUTH);

        setContentPane(root);
        registerShortcuts();

        controller.addDataChangeListener(() -> SwingUtilities.invokeLater(this::refreshCurrentPage));

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (browser != null) browser.close();
                try {
                    controller.close();
                } catch (Exception ex) {
                    AppLogger.error(FrontendMainWindow.class, "Error closing controller", ex);
                }
                dispose();
                System.exit(0);
            }
        });

        navigateTo("Dashboard");
        autoIndexSamplesOnFirstLaunch();
    }

    private void autoIndexSamplesOnFirstLaunch() {
        if (!controller.shouldAutoImportSamples() || !Files.isDirectory(AppConfig.SAMPLES_DIR)) {
            return;
        }
        setBusy(true, "Indexing built-in sample documents (first launch)...");
        new SwingWorker<BackendDocumentService.ImportReport, Void>() {
            @Override
            protected BackendDocumentService.ImportReport doInBackground() {
                BackendDocumentService.ImportReport report = controller.getDocumentService()
                        .importPaths(List.of(AppConfig.SAMPLES_DIR), true);
                controller.markSampleCorpusInitialized();
                return report;
            }

            @Override
            protected void done() {
                setBusy(false, "Ready");
                try {
                    BackendDocumentService.ImportReport r = get();
                    controller.notifyDataChanged();
                    if (r.importedCount() > 0) {
                        ToastNotification.show(FrontendMainWindow.this,
                                "Indexed " + r.importedCount() + " built-in sample documents.",
                                ToastNotification.Level.SUCCESS);
                    }
                } catch (Exception ex) {
                    AppLogger.error(FrontendMainWindow.class, "First-launch sample indexing failed", ex);
                }
            }
        }.execute();
    }

    private void initPages() {
        dashboardPage = new FrontendDashboardPage(controller, this);
        searchPage = new FrontendSearchPage(controller, this);
        FrontendDocumentLibraryPage libraryPage = new FrontendDocumentLibraryPage(controller, this);
        FrontendIndexManagerPage indexPage = new FrontendIndexManagerPage(controller, this);
        FrontendSearchHistoryPage historyPage = new FrontendSearchHistoryPage(controller, this);
        FrontendPerformanceAnalyticsPage analyticsPage = new FrontendPerformanceAnalyticsPage(controller, this);
        aiWorkspace = new FrontendNexaWorkspace(controller);
        webSearchPage = new FrontendWebSearchPage(controller);
        FrontendSettingsPage settingsPage = new FrontendSettingsPage(controller, this);
        FrontendAboutPage aboutPage = new FrontendAboutPage();

        registerPage("Dashboard", dashboardPage);
        registerPage("Search", searchPage);
        registerPage("Library", libraryPage);
        registerPage("Index", indexPage);
        registerPage("History", historyPage);
        registerPage("Analytics", analyticsPage);
        registerPage("Settings", settingsPage);
        registerPage("About", aboutPage);
        registerPage("AI", aiWorkspace);
        registerPage("Graph", new FrontendKnowledgeGraphPage(controller));
        registerPage("Web", webSearchPage);
    }

    private void registerPage(String key, JPanel panel) {
        pagesPanel.add(panel, key);
        if (panel instanceof FrontendRefreshablePage rp) {
            pageMap.put(key, rp);
        }
    }

    private JPanel buildStatusBar() {
        JPanel bar = new JPanel(new BorderLayout(12, 0));
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, ThemeManager.borderColor()),
                new EmptyBorder(6, 14, 6, 14)
        ));

        statusLabel.setForeground(ThemeManager.mutedTextColor());
        progressBar.setIndeterminate(true);
        progressBar.setVisible(false);
        progressBar.setPreferredSize(new Dimension(150, 14));

        updateThemeToggleIcon();
        themeToggleBtn.setToolTipText("Toggle Light / Dark Theme");
        themeToggleBtn.putClientProperty("JButton.buttonType", "borderless");
        themeToggleBtn.addActionListener(e -> toggleTheme());

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        right.setOpaque(false);
        JButton localBrowser = new JButton("Local browser");
        localBrowser.addActionListener(e -> {
            try {
                if (browser == null) browser = new com.textsearch.services.BackendBrowserServer(controller);
                Desktop.getDesktop().browse(browser.address());
            } catch (Exception ex) {
                ToastNotification.show(this, ex.getMessage(), ToastNotification.Level.ERROR);
            }
        });
        right.add(localBrowser);
        right.add(progressBar);
        right.add(themeToggleBtn);

        bar.add(statusLabel, BorderLayout.CENTER);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    private void updateThemeToggleIcon() {
        boolean dark = ThemeManager.isDarkMode();
        themeToggleBtn.setIcon(IconFactory.createThemeAware(dark ? IconFactory.Kind.SUN : IconFactory.Kind.MOON, 16));
        themeToggleBtn.setText(dark ? "Light Mode" : "Dark Mode");
    }

    private void toggleTheme() {
        AppSettings cur = controller.getSettings();
        AppSettings next = new AppSettings(
                !cur.darkTheme(), cur.defaultSearchMode(), cur.maxSearchResults(),
                cur.fontSize(), cur.removeStopWords(), cur.enableStemming(), cur.autoIndexOnImport()
        );
        try {
            controller.updateSettings(next, false);
            updateThemeToggleIcon();
            refreshCurrentPage();
        } catch (Exception ex) {
            ToastNotification.show(this, "Theme toggle failed: " + ex.getMessage(), ToastNotification.Level.ERROR);
        }
    }

    public void navigateTo(String key) {
        if ("Study".equals(key)) {
            currentPageKey = key;
            sidebar.setActive(key);
            cardLayout.show(pagesPanel, "AI");
            aiWorkspace.focusStudy();
            return;
        }
        this.currentPageKey = key;
        sidebar.setActive(key);
        cardLayout.show(pagesPanel, key);
        refreshCurrentPage();
    }

    public void openAndSearch(String query, SearchMode mode) {
        openAndSearch(query, mode, "All", false);
    }

    public void openAndSearch(String query, SearchMode mode, String fileType, boolean showTools) {
        navigateTo("Search");
        searchPage.runProgrammaticSearch(query, mode, fileType, showTools);
    }

    public void refreshCurrentPage() {
        FrontendRefreshablePage page = pageMap.get(currentPageKey);
        if (page != null) {
            page.refreshData();
        }
    }

    public void setBusy(boolean busy, String statusText) {
        Runnable task = () -> {
            progressBar.setVisible(busy);
            statusLabel.setText(statusText != null ? statusText : (busy ? "Working..." : "Ready"));
        };
        if (SwingUtilities.isEventDispatchThread()) {
            task.run();
        } else {
            SwingUtilities.invokeLater(task);
        }
    }

    public void triggerFileImport() {
        JFileChooser fc = new JFileChooser();
        fc.setMultiSelectionEnabled(true);
        fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(
                "Supported documents and source files",
                com.textsearch.services.DocumentExtractor.SUPPORTED_EXTENSIONS.toArray(String[]::new)
        ));
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            List<Path> paths = Arrays.stream(fc.getSelectedFiles()).map(File::toPath).toList();
            importPathsInBackground(paths);
        }
    }

    public void triggerFolderImport() {
        JFileChooser fc = new JFileChooser();
        fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            importPathsInBackground(List.of(fc.getSelectedFile().toPath()));
        }
    }

    public void triggerSampleImport() {
        Path samplesDir = AppConfig.SAMPLES_DIR;
        if (!Files.isDirectory(samplesDir)) {
            ToastNotification.show(this, "sample_documents folder not found.", ToastNotification.Level.WARNING);
            return;
        }
        importPathsInBackground(List.of(samplesDir));
    }

    public void importPathsInBackground(List<Path> paths) {
        setBusy(true, "Importing and indexing documents...");
        new SwingWorker<BackendDocumentService.ImportReport, Void>() {
            @Override
            protected BackendDocumentService.ImportReport doInBackground() {
                return controller.getDocumentService().importPaths(paths, controller.getSettings().autoIndexOnImport());
            }

            @Override
            protected void done() {
                setBusy(false, "Ready");
                try {
                    BackendDocumentService.ImportReport r = get();
                    controller.notifyDataChanged();
                    String summary = String.format("Imported %d | Duplicates skipped %d | Errors %d",
                            r.importedCount(), r.duplicateCount(), r.failedCount());
                    ToastNotification.show(FrontendMainWindow.this, summary,
                            r.failedCount() > 0 ? ToastNotification.Level.WARNING : ToastNotification.Level.SUCCESS);

                    if (!r.errors().isEmpty() || !r.duplicateNames().isEmpty()) {
                        StringBuilder msg = new StringBuilder();
                        if (!r.duplicateNames().isEmpty()) {
                            msg.append("Skipped duplicate(s) via SHA-256:\n")
                                    .append(String.join("\n", r.duplicateNames().stream().limit(10).toList()))
                                    .append("\n\n");
                        }
                        if (!r.errors().isEmpty()) {
                            msg.append("Errors:\n")
                                    .append(String.join("\n", r.errors().stream().limit(10).toList()));
                        }
                        JOptionPane.showMessageDialog(FrontendMainWindow.this, msg.toString().trim(),
                                "Import Summary", JOptionPane.INFORMATION_MESSAGE);
                    }
                } catch (Exception ex) {
                    ToastNotification.show(FrontendMainWindow.this, "Import error: " + ex.getMessage(), ToastNotification.Level.ERROR);
                }
            }
        }.execute();
    }

    public void triggerFullRebuild() {
        setBusy(true, "Rebuilding inverted index and Trie...");
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                controller.getIndexService().rebuildFullIndex();
                return null;
            }

            @Override
            protected void done() {
                setBusy(false, "Ready");
                try {
                    get();
                    controller.notifyDataChanged();
                    ToastNotification.show(FrontendMainWindow.this, "Index rebuilt successfully.", ToastNotification.Level.SUCCESS);
                } catch (Exception ex) {
                    ToastNotification.show(FrontendMainWindow.this, "Rebuild failed: " + ex.getMessage(), ToastNotification.Level.ERROR);
                }
            }
        }.execute();
    }

    private void registerShortcuts() {
        JRootPane root = getRootPane();
        InputMap im = root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = root.getActionMap();

        int mask = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        String[] keys = {"Dashboard", "Search", "Library", "Index", "History", "Analytics", "Settings", "About"};
        for (int i = 0; i < keys.length; i++) {
            String pageKey = keys[i];
            String actionId = "nav_" + pageKey;
            im.put(KeyStroke.getKeyStroke(KeyEvent.VK_1 + i, mask), actionId);
            am.put(actionId, new AbstractAction() {
                public void actionPerformed(ActionEvent e) { navigateTo(pageKey); }
            });
        }

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F, mask), "focusSearch");
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_K, mask), "focusSearch");
        am.put("focusSearch", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                navigateTo("Search");
                searchPage.focusQueryField();
            }
        });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_O, mask), "importFiles");
        am.put("importFiles", new AbstractAction() {
            public void actionPerformed(ActionEvent e) { triggerFileImport(); }
        });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_B, mask), "toggleSidebar");
        am.put("toggleSidebar", new AbstractAction() {
            public void actionPerformed(ActionEvent e) { sidebar.toggleCollapsed(); }
        });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), "refreshPage");
        am.put("refreshPage", new AbstractAction() {
            public void actionPerformed(ActionEvent e) { refreshCurrentPage(); }
        });
    }
}
