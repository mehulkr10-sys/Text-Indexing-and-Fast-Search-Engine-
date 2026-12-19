package com.textsearch.ui.pages;

import com.textsearch.config.ThemeManager;
import com.textsearch.controllers.BackendAppController;
import com.textsearch.models.DocumentRecord;
import com.textsearch.models.IndexStats;
import com.textsearch.models.SearchHistoryEntry;
import com.textsearch.ui.FrontendMainWindow;
import com.textsearch.ui.components.ChartThemeHelper;
import com.textsearch.ui.components.IconFactory;
import com.textsearch.ui.components.RoundedPanel;
import com.textsearch.ui.components.StatCard;
import com.textsearch.utils.FormatUtils;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.data.category.DefaultCategoryDataset;
import org.jfree.data.general.DefaultPieDataset;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;
import java.util.Map;

/**
 * Interactive Dashboard displaying real-time corpus, index, search, and storage analytics.
 */
public class FrontendDashboardPage extends JPanel implements FrontendRefreshablePage {
    private final BackendAppController controller;
    private final FrontendMainWindow mainFrame;

    private final StatCard docsCard;
    private final StatCard wordsCard;
    private final StatCard uniqueTermsCard;
    private final StatCard searchesCard;
    private final StatCard avgTimeCard;
    private final StatCard storageCard;

    private final JLabel indexStatusLabel = new JLabel("Checking index status...");
    private final DefaultPieDataset<String> typeDataset = new DefaultPieDataset<>();
    private final DefaultCategoryDataset activityDataset = new DefaultCategoryDataset();
    private JFreeChart typeChart;
    private JFreeChart activityChart;

    private final DefaultTableModel recentDocsModel = new DefaultTableModel(
            new String[]{"Document", "Type", "Words", "Uploaded"}, 0) {
        public boolean isCellEditable(int r, int c) { return false; }
    };
    private final DefaultTableModel recentSearchesModel = new DefaultTableModel(
            new String[]{"Query", "Mode", "Results", "Time"}, 0) {
        public boolean isCellEditable(int r, int c) { return false; }
    };
    private final DefaultTableModel topKeywordsModel = new DefaultTableModel(
            new String[]{"Keyword", "Searches"}, 0) {
        public boolean isCellEditable(int r, int c) { return false; }
    };

    public FrontendDashboardPage(BackendAppController controller, FrontendMainWindow mainFrame) {
        this.controller = controller;
        this.mainFrame = mainFrame;

        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(20, 24, 20, 24));
        setOpaque(false);

        // Header + Quick Actions
        JPanel header = new JPanel(new BorderLayout(12, 8));
        header.setOpaque(false);
        JPanel titleBox = new JPanel();
        titleBox.setOpaque(false);
        titleBox.setLayout(new BoxLayout(titleBox, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Dashboard Overview");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 24f));
        JLabel sub = new JLabel("Live corpus metrics, indexing health, search activity, and quick actions");
        sub.setForeground(ThemeManager.mutedTextColor());
        titleBox.add(title);
        titleBox.add(sub);

        JPanel quickActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        quickActions.setOpaque(false);
        JButton uploadBtn = new JButton("Upload Documents", IconFactory.createThemeAware(IconFactory.Kind.UPLOAD, 16));
        uploadBtn.setToolTipText("Import TXT, PDF, DOCX, CSV, MD, or HTML files (Ctrl+O)");
        uploadBtn.addActionListener(e -> mainFrame.triggerFileImport());

        JButton sampleBtn = new JButton("Load Samples", IconFactory.createThemeAware(IconFactory.Kind.FOLDER, 16));
        sampleBtn.setToolTipText("Import all educational files from sample_documents/");
        sampleBtn.addActionListener(e -> mainFrame.triggerSampleImport());

        JButton searchBtn = new JButton("Go to Search", IconFactory.createThemeAware(IconFactory.Kind.SEARCH, 16));
        searchBtn.setToolTipText("Jump to Search Engine (Ctrl+2)");
        searchBtn.addActionListener(e -> mainFrame.navigateTo("Search"));

        quickActions.add(uploadBtn);
        quickActions.add(sampleBtn);
        quickActions.add(searchBtn);

        header.add(titleBox, BorderLayout.WEST);
        header.add(quickActions, BorderLayout.EAST);

        // Main scrollable content
        JPanel content = new JPanel();
        content.setOpaque(false);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));

        // Indexing status banner
        RoundedPanel statusBanner = new RoundedPanel(12, true);
        statusBanner.setLayout(new BorderLayout(10, 0));
        statusBanner.setBorder(new EmptyBorder(10, 14, 10, 14));
        statusBanner.setMaximumSize(new Dimension(Integer.MAX_VALUE, 48));
        indexStatusLabel.setIcon(IconFactory.create(IconFactory.Kind.INDEX, 16, ThemeManager.accentColor()));
        JButton rebuildBtn = new JButton("Rebuild Index", IconFactory.createThemeAware(IconFactory.Kind.REFRESH, 14));
        rebuildBtn.addActionListener(e -> mainFrame.triggerFullRebuild());
        statusBanner.add(indexStatusLabel, BorderLayout.CENTER);
        statusBanner.add(rebuildBtn, BorderLayout.EAST);

        // 6 KPI Cards in responsive grid
        JPanel kpiGrid = new JPanel(new GridLayout(2, 3, 12, 12));
        kpiGrid.setOpaque(false);
        kpiGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 230));
        docsCard = new StatCard("TOTAL DOCUMENTS", "0", "Stored in SQLite", IconFactory.Kind.LIBRARY, ThemeManager.accentColor());
        wordsCard = new StatCard("INDEXED WORDS", "0", "Processed token occurrences", IconFactory.Kind.INDEX, ThemeManager.successColor());
        uniqueTermsCard = new StatCard("UNIQUE KEYWORDS", "0", "Dictionary & Trie terms", IconFactory.Kind.SEARCH, new Color(168, 85, 247));
        searchesCard = new StatCard("TOTAL SEARCHES", "0", "Recorded queries", IconFactory.Kind.HISTORY, ThemeManager.warningColor());
        avgTimeCard = new StatCard("AVG SEARCH TIME", "0.00 ms", "Across all queries", IconFactory.Kind.ANALYTICS, new Color(20, 184, 166));
        storageCard = new StatCard("DATABASE SIZE", "0 B", "SQLite + index storage", IconFactory.Kind.DATABASE, new Color(244, 114, 182));

        kpiGrid.add(docsCard);
        kpiGrid.add(wordsCard);
        kpiGrid.add(uniqueTermsCard);
        kpiGrid.add(searchesCard);
        kpiGrid.add(avgTimeCard);
        kpiGrid.add(storageCard);

        // Charts Row
        JPanel chartsRow = new JPanel(new GridLayout(1, 2, 12, 12));
        chartsRow.setOpaque(false);
        chartsRow.setPreferredSize(new Dimension(0, 260));
        chartsRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 280));

        typeChart = ChartFactory.createPieChart("Documents by File Type", typeDataset, true, true, false);
        ChartThemeHelper.applyTheme(typeChart);
        RoundedPanel pieCard = new RoundedPanel(14, true);
        pieCard.setLayout(new BorderLayout());
        pieCard.setBorder(new EmptyBorder(8, 8, 8, 8));
        pieCard.add(new ChartPanel(typeChart), BorderLayout.CENTER);

        activityChart = ChartFactory.createBarChart(
                "Search Activity (Recent Days)", "Date", "Searches",
                activityDataset, PlotOrientation.VERTICAL, false, true, false);
        ChartThemeHelper.applyTheme(activityChart);
        RoundedPanel barCard = new RoundedPanel(14, true);
        barCard.setLayout(new BorderLayout());
        barCard.setBorder(new EmptyBorder(8, 8, 8, 8));
        barCard.add(new ChartPanel(activityChart), BorderLayout.CENTER);

        chartsRow.add(pieCard);
        chartsRow.add(barCard);

        // Bottom 3 tables row
        JPanel tablesRow = new JPanel(new GridLayout(1, 3, 12, 12));
        tablesRow.setOpaque(false);
        tablesRow.setPreferredSize(new Dimension(0, 240));
        tablesRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 320));

        tablesRow.add(wrapTableCard("Recently Uploaded Documents", recentDocsModel));
        tablesRow.add(wrapTableCard("Recent Search Queries", recentSearchesModel));
        tablesRow.add(wrapTableCard("Most Searched Keywords", topKeywordsModel));

        content.add(statusBanner);
        content.add(Box.createVerticalStrut(12));
        content.add(kpiGrid);
        content.add(Box.createVerticalStrut(12));
        content.add(chartsRow);
        content.add(Box.createVerticalStrut(12));
        content.add(tablesRow);

        JScrollPane scrollPane = new JScrollPane(content);
        scrollPane.setBorder(null);
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        add(header, BorderLayout.NORTH);
        add(scrollPane, BorderLayout.CENTER);
    }

    private RoundedPanel wrapTableCard(String heading, DefaultTableModel model) {
        RoundedPanel card = new RoundedPanel(14, true);
        card.setLayout(new BorderLayout(0, 8));
        card.setBorder(new EmptyBorder(12, 14, 12, 14));
        JLabel label = new JLabel(heading);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 13.5f));
        JTable table = new JTable(model);
        table.setFillsViewportHeight(true);
        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(BorderFactory.createLineBorder(ThemeManager.borderColor()));
        card.add(label, BorderLayout.NORTH);
        card.add(sp, BorderLayout.CENTER);
        return card;
    }

    @Override
    public void refreshData() {
        SwingWorker<DashboardSnapshot, Void> worker = new SwingWorker<>() {
            @Override
            protected DashboardSnapshot doInBackground() throws Exception {
                IndexStats stats = controller.getIndexService().getStats();
                int totalSearches = controller.getSearchService().getTotalSearches();
                double avgMs = controller.getSearchService().getAverageExecutionTimeMs();
                List<DocumentRecord> recentDocs = controller.getDocumentService().getRecentDocuments(8);
                List<SearchHistoryEntry> recentHistory = controller.getSearchService().getHistory(null, null, 8);
                Map<String, Integer> topKeywords = controller.getSearchService().getTopKeywords(8);
                Map<String, Integer> fileTypes = controller.getDocumentService().getDocumentTypeDistribution();
                Map<String, Integer> dailyActivity = controller.getSearchService().getDailySearchCounts(10);
                return new DashboardSnapshot(stats, totalSearches, avgMs, recentDocs, recentHistory,
                        topKeywords, fileTypes, dailyActivity);
            }

            @Override
            protected void done() {
                try {
                    DashboardSnapshot s = get();
                    docsCard.setStat(FormatUtils.formatNumber(s.stats.totalDocuments()), "Indexed & persisted");
                    wordsCard.setStat(FormatUtils.formatNumber(s.stats.totalWords()), "Total indexed tokens");
                    uniqueTermsCard.setStat(FormatUtils.formatNumber(s.stats.uniqueTerms()),
                            FormatUtils.formatNumber(s.stats.totalPostings()) + " postings");
                    searchesCard.setStat(FormatUtils.formatNumber(s.totalSearches), "Executed searches");
                    avgTimeCard.setStat(FormatUtils.formatDurationMs(s.avgMs), "Average query latency");
                    storageCard.setStat(FormatUtils.formatBytes(s.stats.sqliteDbBytes()),
                            "In-memory est: " + FormatUtils.formatBytes(s.stats.estimatedMemoryBytes()));

                    indexStatusLabel.setText("Index Status: " + s.stats.healthMessage()
                            + "   |   Last Indexed: " + s.stats.lastIndexedAt()
                            + "   |   Build Time: " + s.stats.indexBuildTimeMs() + " ms");

                    typeDataset.clear();
                    if (s.fileTypes.isEmpty()) {
                        typeDataset.setValue("No Documents", 1);
                    } else {
                        s.fileTypes.forEach(typeDataset::setValue);
                    }

                    activityDataset.clear();
                    if (s.dailyActivity.isEmpty()) {
                        activityDataset.addValue(0, "Searches", "No Activity");
                    } else {
                        s.dailyActivity.forEach((day, count) -> activityDataset.addValue(count, "Searches", day));
                    }

                    recentDocsModel.setRowCount(0);
                    for (DocumentRecord d : s.recentDocs) {
                        recentDocsModel.addRow(new Object[]{d.name(), d.displayType(), d.wordCount(), d.createdAt()});
                    }

                    recentSearchesModel.setRowCount(0);
                    for (SearchHistoryEntry h : s.recentHistory) {
                        recentSearchesModel.addRow(new Object[]{
                                h.query(), h.mode(), h.resultCount(), FormatUtils.formatDurationMs(h.executionTimeMs())
                        });
                    }

                    topKeywordsModel.setRowCount(0);
                    s.topKeywords.forEach((kw, cnt) -> topKeywordsModel.addRow(new Object[]{kw, cnt}));

                    ChartThemeHelper.applyTheme(typeChart);
                    ChartThemeHelper.applyTheme(activityChart);
                } catch (Exception ex) {
                    indexStatusLabel.setText("Failed loading dashboard metrics: " + ex.getMessage());
                }
            }
        };
        worker.execute();
    }

    private record DashboardSnapshot(
            IndexStats stats,
            int totalSearches,
            double avgMs,
            List<DocumentRecord> recentDocs,
            List<SearchHistoryEntry> recentHistory,
            Map<String, Integer> topKeywords,
            Map<String, Integer> fileTypes,
            Map<String, Integer> dailyActivity
    ) {
    }
}
