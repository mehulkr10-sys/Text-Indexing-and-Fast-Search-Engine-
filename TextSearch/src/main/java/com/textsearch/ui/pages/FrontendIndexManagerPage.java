package com.textsearch.ui.pages;

import com.textsearch.algorithms.PostingLinkedList;
import com.textsearch.config.ThemeManager;
import com.textsearch.controllers.BackendAppController;
import com.textsearch.models.DocumentRecord;
import com.textsearch.models.IndexStats;
import com.textsearch.models.IndexingLogEntry;
import com.textsearch.models.PostingEntry;
import com.textsearch.services.BackendExportService;
import com.textsearch.ui.FrontendMainWindow;
import com.textsearch.ui.components.IconFactory;
import com.textsearch.ui.components.RoundedPanel;
import com.textsearch.ui.components.StatCard;
import com.textsearch.ui.components.ToastNotification;
import com.textsearch.utils.FormatUtils;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * Index Manager page exposing the internal InvertedIndex, PostingLinkedList nodes,
 * term frequencies, integrity checks, recovery, and indexing audit logs.
 */
public class FrontendIndexManagerPage extends JPanel implements FrontendRefreshablePage {
    private final BackendAppController controller;
    private final FrontendMainWindow mainFrame;

    private final StatCard termsCard;
    private final StatCard docsCard;
    private final StatCard postingsCard;
    private final StatCard healthCard;

    private final JLabel metaLine = new JLabel("Index metadata");
    private final JTextField termFilterField = new JTextField(16);

    private final DefaultTableModel termsModel = new DefaultTableModel(
            new String[]{"Keyword (Term)", "Doc Freq (DF)", "Total Occurrences"}, 0) {
        public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable termsTable = new JTable(termsModel);

    private final DefaultTableModel postingsModel = new DefaultTableModel(
            new String[]{"Doc ID", "Document Name", "Frequency", "Word Positions (0-indexed)"}, 0) {
        public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable postingsTable = new JTable(postingsModel);

    private final DefaultTableModel logsModel = new DefaultTableModel(
            new String[]{"Action", "Docs", "Terms", "Duration", "Status", "Details", "Timestamp"}, 0) {
        public boolean isCellEditable(int r, int c) { return false; }
    };

    private List<String> allTerms = List.of();

    public FrontendIndexManagerPage(BackendAppController controller, FrontendMainWindow mainFrame) {
        this.controller = controller;
        this.mainFrame = mainFrame;

        setLayout(new BorderLayout(0, 12));
        setBorder(new EmptyBorder(20, 24, 16, 24));
        setOpaque(false);

        // Header
        JPanel header = new JPanel(new BorderLayout(12, 8));
        header.setOpaque(false);
        JPanel titleBox = new JPanel();
        titleBox.setOpaque(false);
        titleBox.setLayout(new BoxLayout(titleBox, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Index Manager");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 24f));
        metaLine.setForeground(ThemeManager.mutedTextColor());
        titleBox.add(title);
        titleBox.add(metaLine);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton rebuildBtn = new JButton("Rebuild Index", IconFactory.createThemeAware(IconFactory.Kind.REFRESH, 15));
        rebuildBtn.addActionListener(e -> mainFrame.triggerFullRebuild());

        JButton validateBtn = new JButton("Validate Integrity", IconFactory.createThemeAware(IconFactory.Kind.CHECK, 15));
        validateBtn.addActionListener(e -> validateIntegrity());

        JButton recoverBtn = new JButton("Recover Index", IconFactory.createThemeAware(IconFactory.Kind.WARNING, 15));
        recoverBtn.addActionListener(e -> recoverIndex());

        JButton exportBtn = new JButton("Export Stats CSV", IconFactory.createThemeAware(IconFactory.Kind.EXPORT, 15));
        exportBtn.addActionListener(e -> exportIndexStats());

        actions.add(rebuildBtn);
        actions.add(validateBtn);
        actions.add(recoverBtn);
        actions.add(exportBtn);

        header.add(titleBox, BorderLayout.WEST);
        header.add(actions, BorderLayout.EAST);

        // KPI Row
        JPanel kpiRow = new JPanel(new GridLayout(1, 4, 12, 12));
        kpiRow.setOpaque(false);
        kpiRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 115));
        termsCard = new StatCard("UNIQUE TERMS", "0", "HashMap dictionary keys", IconFactory.Kind.INDEX, ThemeManager.accentColor());
        docsCard = new StatCard("INDEXED DOCS", "0", "Active in InvertedIndex", IconFactory.Kind.LIBRARY, ThemeManager.successColor());
        postingsCard = new StatCard("POSTING NODES", "0", "LinkedList entries", IconFactory.Kind.DATABASE, new Color(168, 85, 247));
        healthCard = new StatCard("INDEX HEALTH", "Checking", "Integrity status", IconFactory.Kind.CHECK, ThemeManager.warningColor());
        kpiRow.add(termsCard);
        kpiRow.add(docsCard);
        kpiRow.add(postingsCard);
        kpiRow.add(healthCard);

        // Split inspector: Left = Terms, Right = Posting LinkedList + Logs
        RoundedPanel termsCardPanel = new RoundedPanel(14, true);
        termsCardPanel.setLayout(new BorderLayout(0, 8));
        termsCardPanel.setBorder(new EmptyBorder(12, 14, 12, 14));

        JPanel termTop = new JPanel(new BorderLayout(8, 0));
        termTop.setOpaque(false);
        JLabel termsLbl = new JLabel("Indexed Vocabulary");
        termsLbl.setFont(termsLbl.getFont().deriveFont(Font.BOLD, 14f));
        termFilterField.putClientProperty("JTextField.placeholderText", "Inspect keyword...");
        termFilterField.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { filterTerms(); }
            public void removeUpdate(DocumentEvent e) { filterTerms(); }
            public void changedUpdate(DocumentEvent e) { filterTerms(); }
        });
        termTop.add(termsLbl, BorderLayout.WEST);
        termTop.add(termFilterField, BorderLayout.EAST);

        termsTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        termsTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int row = termsTable.getSelectedRow();
                if (row >= 0) {
                    inspectTerm((String) termsModel.getValueAt(row, 0));
                }
            }
        });
        termsCardPanel.add(termTop, BorderLayout.NORTH);
        termsCardPanel.add(new JScrollPane(termsTable), BorderLayout.CENTER);

        // Right top: Posting List LinkedList inspector
        RoundedPanel postingPanel = new RoundedPanel(14, true);
        postingPanel.setLayout(new BorderLayout(0, 8));
        postingPanel.setBorder(new EmptyBorder(12, 14, 12, 14));
        JLabel postingLbl = new JLabel("Posting Linked List Inspector (DocID -> Freq -> Positions)");
        postingLbl.setFont(postingLbl.getFont().deriveFont(Font.BOLD, 14f));
        postingPanel.add(postingLbl, BorderLayout.NORTH);
        postingPanel.add(new JScrollPane(postingsTable), BorderLayout.CENTER);

        // Right bottom: Indexing Logs
        RoundedPanel logsPanel = new RoundedPanel(14, true);
        logsPanel.setLayout(new BorderLayout(0, 8));
        logsPanel.setBorder(new EmptyBorder(12, 14, 12, 14));
        JLabel logsLbl = new JLabel("Recent Indexing Operations Log");
        logsLbl.setFont(logsLbl.getFont().deriveFont(Font.BOLD, 13.5f));
        JTable logsTable = new JTable(logsModel);
        logsPanel.add(logsLbl, BorderLayout.NORTH);
        logsPanel.add(new JScrollPane(logsTable), BorderLayout.CENTER);

        JSplitPane rightSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, postingPanel, logsPanel);
        rightSplit.setResizeWeight(0.58);
        rightSplit.setBorder(null);

        JSplitPane mainSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, termsCardPanel, rightSplit);
        mainSplit.setResizeWeight(0.38);
        mainSplit.setDividerLocation(400);
        mainSplit.setBorder(null);

        JPanel centerStack = new JPanel(new BorderLayout(0, 12));
        centerStack.setOpaque(false);
        centerStack.add(kpiRow, BorderLayout.NORTH);
        centerStack.add(mainSplit, BorderLayout.CENTER);

        add(header, BorderLayout.NORTH);
        add(centerStack, BorderLayout.CENTER);
    }

    private void inspectTerm(String term) {
        postingsModel.setRowCount(0);
        if (term == null) return;
        List<PostingEntry> entries = controller.getIndexService().getPostingsForTerm(term);
        for (PostingEntry entry : entries) {
            DocumentRecord doc = controller.getSearchEngine().getIndex().getDocument(entry.documentId());
            String docName = doc != null ? doc.name() : "(Unknown Doc)";
            postingsModel.addRow(new Object[]{
                    entry.documentId(),
                    docName,
                    entry.frequency(),
                    entry.positions().toString()
            });
        }
    }

    private void filterTerms() {
        String q = termFilterField.getText().trim().toLowerCase(Locale.ROOT);
        termsModel.setRowCount(0);
        int limit = 2000;
        int added = 0;
        for (String term : allTerms) {
            if (!q.isEmpty() && !term.contains(q)) continue;
            PostingLinkedList pl = controller.getIndexService().getPostingListForTerm(term);
            if (pl == null) continue;
            termsModel.addRow(new Object[]{term, pl.size(), pl.getTotalFrequency()});
            added++;
            if (added >= limit) break;
        }
        if (termsModel.getRowCount() > 0) {
            termsTable.setRowSelectionInterval(0, 0);
        } else {
            postingsModel.setRowCount(0);
        }
    }

    private void validateIntegrity() {
        mainFrame.setBusy(true, "Validating SQLite and index integrity...");
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws Exception {
                return controller.getIndexService().validateIntegrity();
            }

            @Override
            protected void done() {
                mainFrame.setBusy(false, "Ready");
                try {
                    String report = get();
                    JOptionPane.showMessageDialog(mainFrame, report, "Index Integrity Check",
                            report.startsWith("ISSUES") ? JOptionPane.WARNING_MESSAGE : JOptionPane.INFORMATION_MESSAGE);
                    refreshData();
                } catch (Exception ex) {
                    ToastNotification.show(mainFrame, "Validation error: " + ex.getMessage(), ToastNotification.Level.ERROR);
                }
            }
        }.execute();
    }

    private void recoverIndex() {
        int choice = JOptionPane.showConfirmDialog(mainFrame,
                "Rebuild both the SQLite persistent index and in-memory structures from stored documents?",
                "Recover Index", JOptionPane.YES_NO_OPTION);
        if (choice == JOptionPane.YES_OPTION) {
            mainFrame.triggerFullRebuild();
        }
    }

    private void exportIndexStats() {
        try {
            Path p = BackendExportService.exportIndexStats(controller.getSearchEngine().getIndex(), null);
            ToastNotification.show(mainFrame, "Exported index stats: " + p.getFileName(), ToastNotification.Level.SUCCESS);
        } catch (Exception ex) {
            ToastNotification.show(mainFrame, "Export failed: " + ex.getMessage(), ToastNotification.Level.ERROR);
        }
    }

    @Override
    public void refreshData() {
        new SwingWorker<IndexSnapshot, Void>() {
            @Override
            protected IndexSnapshot doInBackground() throws Exception {
                IndexStats stats = controller.getIndexService().getStats();
                List<String> terms = controller.getIndexService().getAllTermsSorted();
                List<IndexingLogEntry> logs = controller.getIndexService().getRecentLogs(25);
                return new IndexSnapshot(stats, terms, logs);
            }

            @Override
            protected void done() {
                try {
                    IndexSnapshot snap = get();
                    IndexStats s = snap.stats;
                    termsCard.setStat(FormatUtils.formatNumber(s.uniqueTerms()),
                            FormatUtils.formatNumber(s.totalWords()) + " total tokens");
                    docsCard.setStat(FormatUtils.formatNumber(s.totalDocuments()),
                            "Build: " + s.indexBuildTimeMs() + " ms");
                    postingsCard.setStat(FormatUtils.formatNumber(s.totalPostings()),
                            "Est. RAM: " + FormatUtils.formatBytes(s.estimatedMemoryBytes()));
                    healthCard.setStat(s.healthy() ? "Healthy" : "Needs Sync",
                            "DB: " + FormatUtils.formatBytes(s.sqliteDbBytes()));
                    metaLine.setText("Last indexed: " + s.lastIndexedAt() + "   |   Status: " + s.healthMessage());

                    allTerms = snap.terms;
                    filterTerms();

                    logsModel.setRowCount(0);
                    for (IndexingLogEntry log : snap.logs) {
                        logsModel.addRow(new Object[]{
                                log.action(), log.documentCount(), log.termCount(),
                                FormatUtils.formatDurationMs(log.durationMs()),
                                log.status(), log.details(), log.createdAt()
                        });
                    }
                } catch (Exception ex) {
                    ToastNotification.show(mainFrame, "Failed loading index stats: " + ex.getMessage(), ToastNotification.Level.ERROR);
                }
            }
        }.execute();
    }

    private record IndexSnapshot(IndexStats stats, List<String> terms, List<IndexingLogEntry> logs) {
    }
}
