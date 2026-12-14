package com.textsearch.ui.pages;

import com.textsearch.config.ThemeManager;
import com.textsearch.controllers.AppController;
import com.textsearch.models.AppSettings;
import com.textsearch.models.SearchMode;
import com.textsearch.ui.MainFrame;
import com.textsearch.ui.components.IconFactory;
import com.textsearch.ui.components.RoundedPanel;
import com.textsearch.ui.components.ToastNotification;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.io.File;
import java.nio.file.Path;

/**
 * Settings page for theme switching, typography, search defaults, text pipeline configuration,
 * SQLite database backup/restore, and settings reset.
 */
public class SettingsPage extends JPanel implements RefreshablePage {
    private final AppController controller;
    private final MainFrame mainFrame;

    private final JCheckBox darkThemeCheck = new JCheckBox("Enable Dark Mode (FlatLaf Dark)");
    private final JSpinner fontSizeSpinner = new JSpinner(new SpinnerNumberModel(14, 11, 22, 1));
    private final JComboBox<SearchMode> defaultModeBox = new JComboBox<>(SearchMode.values());
    private final JSpinner maxResultsSpinner = new JSpinner(new SpinnerNumberModel(100, 10, 5000, 10));
    private final JCheckBox stopWordsCheck = new JCheckBox("Remove English Stop-Words during indexing & search");
    private final JCheckBox stemmingCheck = new JCheckBox("Enable Suffix Stemming (e.g. searching -> search)");
    private final JCheckBox autoIndexCheck = new JCheckBox("Automatically index documents on import");

    public SettingsPage(AppController controller, MainFrame mainFrame) {
        this.controller = controller;
        this.mainFrame = mainFrame;

        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(20, 24, 20, 24));
        setOpaque(false);

        JLabel title = new JLabel("Application Settings");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 24f));

        JPanel sections = new JPanel();
        sections.setOpaque(false);
        sections.setLayout(new BoxLayout(sections, BoxLayout.Y_AXIS));

        // 1. Appearance
        RoundedPanel appearanceCard = createSectionCard("Appearance & Typography");
        appearanceCard.setLayout(new GridLayout(2, 2, 12, 10));
        appearanceCard.add(new JLabel("Theme:"));
        appearanceCard.add(darkThemeCheck);
        appearanceCard.add(new JLabel("Base Font Size (pt):"));
        appearanceCard.add(fontSizeSpinner);

        // 2. Search & Pipeline
        RoundedPanel pipelineCard = createSectionCard("Search & Text Preprocessing Pipeline");
        pipelineCard.setLayout(new GridLayout(5, 2, 12, 10));
        pipelineCard.add(new JLabel("Default Search Mode:"));
        pipelineCard.add(defaultModeBox);
        pipelineCard.add(new JLabel("Maximum Search Results:"));
        pipelineCard.add(maxResultsSpinner);
        pipelineCard.add(new JLabel("Stop-Word Filtering:"));
        pipelineCard.add(stopWordsCheck);
        pipelineCard.add(new JLabel("Stemming:"));
        pipelineCard.add(stemmingCheck);
        pipelineCard.add(new JLabel("Import Behavior:"));
        pipelineCard.add(autoIndexCheck);

        // 3. Database Backup & Restore
        RoundedPanel dbCard = createSectionCard("Database Backup, Restore & Reset");
        dbCard.setLayout(new FlowLayout(FlowLayout.LEFT, 10, 6));
        JButton backupBtn = new JButton("Create SQLite Backup", IconFactory.createThemeAware(IconFactory.Kind.DATABASE, 15));
        backupBtn.addActionListener(e -> backupDatabase());

        JButton restoreBtn = new JButton("Restore from Backup", IconFactory.createThemeAware(IconFactory.Kind.UPLOAD, 15));
        restoreBtn.addActionListener(e -> restoreDatabase());

        JButton resetBtn = new JButton("Reset All Settings", IconFactory.createThemeAware(IconFactory.Kind.REFRESH, 15));
        resetBtn.addActionListener(e -> resetSettings());

        dbCard.add(backupBtn);
        dbCard.add(restoreBtn);
        dbCard.add(resetBtn);

        // Save bar
        JPanel saveBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        saveBar.setOpaque(false);
        JButton saveBtn = new JButton("Save & Apply Settings", IconFactory.createThemeAware(IconFactory.Kind.CHECK, 15));
        saveBtn.addActionListener(e -> saveSettings());
        saveBar.add(saveBtn);

        sections.add(appearanceCard);
        sections.add(Box.createVerticalStrut(12));
        sections.add(pipelineCard);
        sections.add(Box.createVerticalStrut(12));
        sections.add(dbCard);
        sections.add(Box.createVerticalStrut(12));
        JPanel integrations = new JPanel(new FlowLayout(FlowLayout.LEFT));
        integrations.setBorder(BorderFactory.createTitledBorder("Integrations"));
        for (var destination : java.util.Map.of("AI providers and models", "AI", "Folder monitoring and text correction", "Library",
                "Web search credentials", "Web").entrySet()) {
            var link = new JButton(destination.getKey());
            link.addActionListener(event -> mainFrame.navigateTo(destination.getValue()));
            integrations.add(link);
        }
        sections.add(integrations);
        sections.add(mainFrame.aiWorkspace().integrationSettings());
        sections.add(integrationStatus());
        sections.add(saveBar);

        JScrollPane scroll = new JScrollPane(sections);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(16);

        add(title, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
        refreshData();
    }

    private RoundedPanel createSectionCard(String heading) {
        RoundedPanel card = new RoundedPanel(14, true);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder(
                        BorderFactory.createEmptyBorder(), heading,
                        javax.swing.border.TitledBorder.LEFT, javax.swing.border.TitledBorder.TOP,
                        getFont().deriveFont(Font.BOLD, 14f), ThemeManager.accentColor()),
                new EmptyBorder(10, 14, 14, 14)
        ));
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 260));
        return card;
    }

    private void saveSettings() {
        AppSettings updated = new AppSettings(
                darkThemeCheck.isSelected(),
                (SearchMode) defaultModeBox.getSelectedItem(),
                (Integer) maxResultsSpinner.getValue(),
                (Integer) fontSizeSpinner.getValue(),
                stopWordsCheck.isSelected(),
                stemmingCheck.isSelected(),
                autoIndexCheck.isSelected()
        );
        mainFrame.setBusy(true, "Applying settings...");
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                controller.updateSettings(updated, true);
                return null;
            }

            @Override
            protected void done() {
                mainFrame.setBusy(false, "Ready");
                try {
                    get();
                    ToastNotification.show(mainFrame, "Settings saved and applied.", ToastNotification.Level.SUCCESS);
                } catch (Exception ex) {
                    ToastNotification.show(mainFrame, "Failed saving settings: " + ex.getMessage(), ToastNotification.Level.ERROR);
                }
            }
        }.execute();
    }

    private void backupDatabase() {
        JFileChooser fc = new JFileChooser(new File("backups"));
        fc.setSelectedFile(new File("textsearch_backup.db"));
        if (fc.showSaveDialog(mainFrame) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path target = fc.getSelectedFile().toPath();
        mainFrame.setBusy(true, "Creating database backup...");
        new SwingWorker<Path, Void>() {
            @Override
            protected Path doInBackground() throws Exception {
                return controller.getBackupService().createBackup(target);
            }

            @Override
            protected void done() {
                mainFrame.setBusy(false, "Ready");
                try {
                    Path saved = get();
                    ToastNotification.show(mainFrame, "Backup created: " + saved.getFileName(), ToastNotification.Level.SUCCESS);
                } catch (Exception ex) {
                    ToastNotification.show(mainFrame, "Backup failed: " + ex.getMessage(), ToastNotification.Level.ERROR);
                }
            }
        }.execute();
    }

    private void restoreDatabase() {
        JFileChooser fc = new JFileChooser(new File("backups"));
        fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("SQLite Database (*.db)", "db"));
        if (fc.showOpenDialog(mainFrame) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(mainFrame,
                "Restoring will replace your current database with the selected backup. Continue?",
                "Confirm Database Restore", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        Path src = fc.getSelectedFile().toPath();
        mainFrame.setBusy(true, "Restoring database and reloading index...");
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                controller.getBackupService().restoreBackup(src);
                controller.getIndexService().initializeOnStartup();
                return null;
            }

            @Override
            protected void done() {
                mainFrame.setBusy(false, "Ready");
                try {
                    get();
                    controller.notifyDataChanged();
                    ToastNotification.show(mainFrame, "Database restored successfully.", ToastNotification.Level.SUCCESS);
                } catch (Exception ex) {
                    ToastNotification.show(mainFrame, "Restore failed: " + ex.getMessage(), ToastNotification.Level.ERROR);
                }
            }
        }.execute();
    }

    private void resetSettings() {
        int choice = JOptionPane.showConfirmDialog(mainFrame,
                "Reset all settings to defaults and rebuild index if preprocessing changed?",
                "Reset Settings", JOptionPane.YES_NO_OPTION);
        if (choice != JOptionPane.YES_OPTION) return;
        try {
            controller.resetSettings();
            refreshData();
            ToastNotification.show(mainFrame, "Settings reset to defaults.", ToastNotification.Level.SUCCESS);
        } catch (Exception ex) {
            ToastNotification.show(mainFrame, "Reset failed: " + ex.getMessage(), ToastNotification.Level.ERROR);
        }
    }

    private JPanel integrationStatus() {
        var panel = new JPanel(new GridLayout(0, 2, 8, 6));
        panel.setBorder(BorderFactory.createTitledBorder("Local integrations"));
        addProbe(panel, "Test OCR", () -> runCheck(System.getProperty("indexora.ocr.executable", "tesseract"), "--version")
                ? "Tesseract is available." : "Tesseract is unavailable. See AI_SETUP.md.");
        addProbe(panel, "Test voice setup", () -> {
            String model = System.getProperty("indexora.voice.model", System.getenv("INDEXORA_VOSK_MODEL"));
            if (model == null || !java.nio.file.Files.isDirectory(Path.of(model))) return "Set INDEXORA_VOSK_MODEL to a model directory.";
            if (!java.nio.file.Files.isRegularFile(Path.of("tools/voice_search.py"))) return "Voice helper is unavailable.";
            String interpreter = java.nio.file.Files.isRegularFile(Path.of(".voice-env/Scripts/python.exe"))
                    ? ".voice-env/Scripts/python.exe" : "python";
            return runCheck(System.getProperty("indexora.voice.python", interpreter), "-c", "import vosk, sounddevice")
                    ? "Model folder and voice dependencies found." : "Install Vosk and sounddevice. See AI_SETUP.md.";
        });
        addProbe(panel, "Test Qdrant", () -> {
            var uri = java.net.URI.create("http://127.0.0.1:" + Integer.getInteger("indexora.qdrant.port", 6333) + "/readyz");
            var request = java.net.http.HttpRequest.newBuilder(uri).timeout(java.time.Duration.ofSeconds(3)).build();
            int status = java.net.http.HttpClient.newHttpClient().send(request, java.net.http.HttpResponse.BodyHandlers.discarding()).statusCode();
            return status == 200 ? "Qdrant is ready." : "Qdrant returned HTTP " + status + ".";
        });
        return panel;
    }

    private static void addProbe(JPanel panel, String name, java.util.concurrent.Callable<String> probe) {
        var button = new JButton(name);
        var status = new JLabel("Unchecked");
        panel.add(button);
        panel.add(status);
        button.addActionListener(event -> {
            button.setEnabled(false);
            status.setText("Checking…");
            new SwingWorker<String, Void>() {
                protected String doInBackground() throws Exception { return probe.call(); }
                protected void done() {
                    button.setEnabled(true);
                    try { status.setText(get()); }
                    catch (Exception failure) { status.setText("Unavailable. Check setup in AI_SETUP.md."); }
                }
            }.execute();
        });
    }

    private static boolean runCheck(String... command) throws Exception {
        var process = new ProcessBuilder(command).redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
        try { return process.waitFor(5, java.util.concurrent.TimeUnit.SECONDS) && process.exitValue() == 0; }
        finally { if (process.isAlive()) process.destroyForcibly(); }
    }

    @Override
    public void refreshData() {
        AppSettings s = controller.getSettings();
        darkThemeCheck.setSelected(s.darkTheme());
        fontSizeSpinner.setValue(s.fontSize());
        defaultModeBox.setSelectedItem(s.defaultSearchMode());
        maxResultsSpinner.setValue(s.maxSearchResults());
        stopWordsCheck.setSelected(s.removeStopWords());
        stemmingCheck.setSelected(s.enableStemming());
        autoIndexCheck.setSelected(s.autoIndexOnImport());
    }
}
