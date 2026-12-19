package com.textsearch.ui.pages;

import com.textsearch.config.ThemeManager;
import com.textsearch.controllers.BackendAppController;
import com.textsearch.models.BenchmarkResult;
import com.textsearch.services.BackendBenchmarkService;
import com.textsearch.ui.FrontendMainWindow;
import com.textsearch.ui.components.ChartThemeHelper;
import com.textsearch.ui.components.IconFactory;
import com.textsearch.ui.components.RoundedPanel;
import com.textsearch.ui.components.StatCard;
import com.textsearch.ui.components.ToastNotification;
import com.textsearch.utils.FormatUtils;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.data.category.DefaultCategoryDataset;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;

/**
 * Interactive Performance Analytics page running genuine warm-up + multi-iteration
 * benchmarks across equivalent algorithm pairs and plotting JFreeChart comparisons.
 */
public class FrontendPerformanceAnalyticsPage extends JPanel implements FrontendRefreshablePage {
    private BackendBenchmarkService.SuiteReport lastReport;
    private final BackendAppController controller;
    private final FrontendMainWindow mainFrame;

    private final JTextField keywordField = new JTextField("java", 12);
    private final JTextField phraseField = new JTextField("binary search tree", 18);
    private final JComboBox<DatasetOption> datasetBox = new JComboBox<>(new DatasetOption[]{
            new DatasetOption(0, "Active Library Corpus"),
            new DatasetOption(100, "Synthetic 100 Documents"),
            new DatasetOption(500, "Synthetic 500 Documents"),
            new DatasetOption(1000, "Synthetic 1,000 Documents"),
            new DatasetOption(5000, "Synthetic 5,000 Documents")
    });
    private final JButton runBtn = new JButton("Run Benchmark Suite",
            IconFactory.createThemeAware(IconFactory.Kind.ANALYTICS, 16));

    private final StatCard docsCard;
    private final StatCard buildTimeCard;
    private final StatCard memoryCard;
    private final StatCard speedupCard;

    private final DefaultCategoryDataset lookupChartData = new DefaultCategoryDataset();
    private final DefaultCategoryDataset sortChartData = new DefaultCategoryDataset();
    private JFreeChart lookupChart;
    private JFreeChart sortChart;

    private final DefaultTableModel tableModel = new DefaultTableModel(
            new String[]{
                    "Task Category", "Algorithm", "Time Complexity", "Space Complexity",
                    "Items", "Matches", "Warmup/Iters", "Avg (µs)", "Min (µs)", "Max (µs)", "Purpose"
            }, 0) {
        public boolean isCellEditable(int r, int c) { return false; }
    };

    private record DatasetOption(int syntheticCount, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    public FrontendPerformanceAnalyticsPage(BackendAppController controller, FrontendMainWindow mainFrame) {
        this.controller = controller;
        this.mainFrame = mainFrame;

        setLayout(new BorderLayout(0, 12));
        setBorder(new EmptyBorder(20, 24, 16, 24));
        setOpaque(false);

        // Header + controls
        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.setOpaque(false);
        JLabel title = new JLabel("Performance Analytics & Algorithm Benchmarks");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 24f));

        RoundedPanel controlBar = new RoundedPanel(14, true);
        controlBar.setLayout(new FlowLayout(FlowLayout.LEFT, 10, 8));
        controlBar.setBorder(new EmptyBorder(4, 8, 4, 8));

        runBtn.addActionListener(e -> runBenchmarks());
        controlBar.add(new JLabel("Keyword:"));
        controlBar.add(keywordField);
        controlBar.add(new JLabel("Exact Phrase:"));
        controlBar.add(phraseField);
        controlBar.add(new JLabel("Dataset:"));
        controlBar.add(datasetBox);
        controlBar.add(runBtn);
        var export = new JButton("Export CSV");
        export.addActionListener(event -> exportBenchmark());
        controlBar.add(export);

        top.add(title, BorderLayout.NORTH);
        top.add(controlBar, BorderLayout.CENTER);

        // Body scrollable
        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

        JPanel kpis = new JPanel(new GridLayout(1, 4, 12, 12));
        kpis.setOpaque(false);
        kpis.setMaximumSize(new Dimension(Integer.MAX_VALUE, 115));
        docsCard = new StatCard("BENCHMARKED DOCS", "0", "Corpus size", IconFactory.Kind.LIBRARY, ThemeManager.accentColor());
        buildTimeCard = new StatCard("INDEX BUILD TIME", "0 ms", "InvertedIndex + Trie", IconFactory.Kind.INDEX, ThemeManager.successColor());
        memoryCard = new StatCard("EST. INDEX MEMORY", "0 B", "In-memory footprint", IconFactory.Kind.DATABASE, new Color(168, 85, 247));
        speedupCard = new StatCard("INDEX SPEEDUP", "—", "Linear vs Inverted Index", IconFactory.Kind.ANALYTICS, ThemeManager.warningColor());
        kpis.add(docsCard);
        kpis.add(buildTimeCard);
        kpis.add(memoryCard);
        kpis.add(speedupCard);

        // Charts Row
        JPanel chartsRow = new JPanel(new GridLayout(1, 2, 12, 12));
        chartsRow.setOpaque(false);
        chartsRow.setPreferredSize(new Dimension(0, 260));
        chartsRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 280));

        lookupChart = ChartFactory.createBarChart(
                "Retrieval & Pattern Matching (Lower µs is Faster)",
                "Algorithm", "Avg Time (µs)", lookupChartData,
                PlotOrientation.VERTICAL, true, true, false);
        ChartThemeHelper.applyTheme(lookupChart);
        RoundedPanel c1 = new RoundedPanel(14, true);
        c1.setLayout(new BorderLayout());
        c1.setBorder(new EmptyBorder(8, 8, 8, 8));
        c1.add(new ChartPanel(lookupChart), BorderLayout.CENTER);

        sortChart = ChartFactory.createBarChart(
                "Sorting & Prefix Lookup (Avg Time µs)",
                "Algorithm", "Avg Time (µs)", sortChartData,
                PlotOrientation.VERTICAL, true, true, false);
        ChartThemeHelper.applyTheme(sortChart);
        RoundedPanel c2 = new RoundedPanel(14, true);
        c2.setLayout(new BorderLayout());
        c2.setBorder(new EmptyBorder(8, 8, 8, 8));
        c2.add(new ChartPanel(sortChart), BorderLayout.CENTER);

        chartsRow.add(c1);
        chartsRow.add(c2);

        // Results table
        RoundedPanel tableCard = new RoundedPanel(14, true);
        tableCard.setLayout(new BorderLayout(0, 8));
        tableCard.setBorder(new EmptyBorder(12, 14, 12, 14));
        JLabel noteLbl = new JLabel(
                "Note: Benchmarks only compare algorithms performing equivalent tasks (Lookup vs Lookup, Exact Phrase vs Exact Phrase, Prefix vs Prefix, Sort vs Sort). Includes JVM warm-up iterations.");
        noteLbl.setForeground(ThemeManager.mutedTextColor());
        JTable table = new JTable(tableModel);
        table.setFillsViewportHeight(true);
        JScrollPane tableScroll = new JScrollPane(table);
        tableScroll.setPreferredSize(new Dimension(0, 230));
        tableCard.add(noteLbl, BorderLayout.NORTH);
        tableCard.add(tableScroll, BorderLayout.CENTER);

        body.add(kpis);
        body.add(Box.createVerticalStrut(12));
        body.add(chartsRow);
        body.add(Box.createVerticalStrut(12));
        body.add(tableCard);

        JScrollPane mainScroll = new JScrollPane(body);
        mainScroll.setBorder(null);
        mainScroll.setOpaque(false);
        mainScroll.getViewport().setOpaque(false);
        mainScroll.getVerticalScrollBar().setUnitIncrement(16);

        add(top, BorderLayout.NORTH);
        add(mainScroll, BorderLayout.CENTER);
    }

    private void exportBenchmark() {
        var report = lastReport;
        if (report == null) { JOptionPane.showMessageDialog(this, "Run the benchmark suite first."); return; }
        var chooser = new JFileChooser();
        chooser.setSelectedFile(new java.io.File("indexora-benchmark.csv"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        var path = chooser.getSelectedFile().toPath();
        new SwingWorker<Void, Void>() {
            protected Void doInBackground() throws Exception {
                var csv = new StringBuilder("Category,Algorithm,Inputs,Matches,Iterations,Mean microseconds\n");
                for (var result : report.results()) csv.append(String.format(java.util.Locale.ROOT,
                        "\"%s\",\"%s\",%d,%d,%d,%.6f%n", result.category(), result.algorithmName(),
                        result.documentsSearched(), result.matchesFound(), result.measuredIterations(), result.averageTimeUs()));
                java.nio.file.Files.writeString(path, csv, java.nio.file.StandardOpenOption.CREATE_NEW);
                return null;
            }
            protected void done() {
                try { get(); JOptionPane.showMessageDialog(FrontendPerformanceAnalyticsPage.this, "Saved " + path); }
                catch (Exception failure) { JOptionPane.showMessageDialog(FrontendPerformanceAnalyticsPage.this, failure.getMessage()); }
            }
        }.execute();
    }

    private void runBenchmarks() {
        DatasetOption opt = (DatasetOption) datasetBox.getSelectedItem();
        int syntheticCount = opt != null ? opt.syntheticCount() : 0;
        if (syntheticCount == 0 && controller.getSearchEngine().getIndex().getDocumentCount() == 0) {
            ToastNotification.show(mainFrame,
                    "Active library is empty. Load sample documents or pick a synthetic dataset.",
                    ToastNotification.Level.WARNING);
            return;
        }

        runBtn.setEnabled(false);
        mainFrame.setBusy(true, "Running warm-up and benchmark iterations...");

        String kw = keywordField.getText();
        String phrase = phraseField.getText();

        new SwingWorker<BackendBenchmarkService.SuiteReport, Void>() {
            @Override
            protected BackendBenchmarkService.SuiteReport doInBackground() {
                return controller.getBenchmarkService().runSuite(kw, phrase, syntheticCount);
            }

            @Override
            protected void done() {
                runBtn.setEnabled(true);
                mainFrame.setBusy(false, "Ready");
                try {
                    renderReport(get());
                    ToastNotification.show(mainFrame, "Benchmark suite completed.", ToastNotification.Level.SUCCESS);
                } catch (Exception ex) {
                    ToastNotification.show(mainFrame, "Benchmark failed: " + ex.getMessage(), ToastNotification.Level.ERROR);
                }
            }
        }.execute();
    }

    private void renderReport(BackendBenchmarkService.SuiteReport report) {
        lastReport = report;
        docsCard.setStat(FormatUtils.formatNumber(report.documentCount()),
                FormatUtils.formatNumber(report.uniqueTerms()) + " unique terms");
        buildTimeCard.setStat(report.indexBuildTimeMs() + " ms", "Full corpus indexing");
        memoryCard.setStat(FormatUtils.formatBytes(report.estimatedMemoryBytes()), "Estimated RAM footprint");

        double linearAvg = 0.0;
        double indexedAvg = 0.0;

        lookupChartData.clear();
        sortChartData.clear();
        tableModel.setRowCount(0);

        for (BenchmarkResult r : report.results()) {
            tableModel.addRow(new Object[]{
                    r.category(),
                    r.algorithmName(),
                    r.timeComplexity(),
                    r.spaceComplexity(),
                    FormatUtils.formatNumber(r.documentsSearched()),
                    r.matchesFound(),
                    r.warmupIterations() + " / " + r.measuredIterations(),
                    String.format("%.2f", r.averageTimeUs()),
                    String.format("%.2f", r.minTimeUs()),
                    String.format("%.2f", r.maxTimeUs()),
                    r.purposeDescription()
            });

            if (r.algorithmName().startsWith("Linear Search")) linearAvg = r.averageTimeUs();
            if (r.algorithmName().startsWith("Inverted Index")) indexedAvg = r.averageTimeUs();

            if (r.category().equals("Single-Token Lookup") || r.category().equals("Exact Phrase Matching")) {
                lookupChartData.addValue(r.averageTimeUs(), r.category(), shortName(r.algorithmName()));
            } else {
                sortChartData.addValue(r.averageTimeUs(), r.category(), shortName(r.algorithmName()));
            }
        }

        if (indexedAvg > 0 && linearAvg > 0) {
            double factor = linearAvg / indexedAvg;
            speedupCard.setStat(String.format("%.1fx faster", factor),
                    String.format("%.1f µs vs %.1f µs", linearAvg, indexedAvg));
        } else {
            speedupCard.setStat("Measured", "See table below");
        }

        ChartThemeHelper.applyTheme(lookupChart);
        ChartThemeHelper.applyTheme(sortChart);
    }

    private String shortName(String name) {
        if (name.contains("Inverted Index")) return "Inverted Index";
        if (name.contains("KMP")) return "KMP";
        if (name.contains("Rabin-Karp")) return "Rabin-Karp";
        if (name.contains("Quick Sort")) return "Quick Sort";
        if (name.contains("Trie")) return "Trie";
        if (name.contains("Linear Vocabulary")) return "Linear Scan";
        return name;
    }

    @Override
    public void refreshData() {
        ChartThemeHelper.applyTheme(lookupChart);
        ChartThemeHelper.applyTheme(sortChart);
    }
}
