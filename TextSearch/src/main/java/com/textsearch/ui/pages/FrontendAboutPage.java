package com.textsearch.ui.pages;

import com.textsearch.config.AppConfig;
import com.textsearch.config.ThemeManager;
import com.textsearch.ui.components.RoundedPanel;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;

/**
 * About page documenting architecture, technology stack, DSA implementations,
 * keyboard shortcuts, and known format limitations.
 */
public class FrontendAboutPage extends JPanel implements FrontendRefreshablePage {

    public FrontendAboutPage() {
        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(20, 24, 20, 24));
        setOpaque(false);

        JLabel title = new JLabel("About " + AppConfig.APP_NAME + " v" + AppConfig.APP_VERSION);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 24f));

        JPanel content = new JPanel();
        content.setOpaque(false);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));

        // Overview Card
        RoundedPanel overview = new RoundedPanel(14, true);
        overview.setLayout(new BorderLayout(0, 8));
        overview.setBorder(new EmptyBorder(14, 16, 14, 16));
        overview.setMaximumSize(new Dimension(Integer.MAX_VALUE, 190));

        JLabel ovTitle = new JLabel(AppConfig.APP_SUBTITLE);
        ovTitle.setFont(ovTitle.getFont().deriveFont(Font.BOLD, 16f));
        JTextArea ovBody = new JTextArea(
                "TextSearch is a modular Java desktop document indexing and fast search engine built with Java Swing, "
                        + "FlatLaf, SQLite, Apache PDFBox, Apache POI, Jsoup, and JFreeChart.\n\n"
                        + "Architecture: Modular MVC (ui -> controllers -> services -> engine/algorithms -> repositories -> database).\n"
                        + "Supported Formats: TXT, text-based PDF, DOCX, CSV, Markdown (.md), and HTML.\n"
                        + "Limitations: Scanned/image-only PDFs without embedded text require external OCR (OCR is not built in)."
        );
        ovBody.setEditable(false);
        ovBody.setOpaque(false);
        ovBody.setLineWrap(true);
        ovBody.setWrapStyleWord(true);
        overview.add(ovTitle, BorderLayout.NORTH);
        overview.add(ovBody, BorderLayout.CENTER);

        // Algorithms Table Card
        RoundedPanel dsaCard = new RoundedPanel(14, true);
        dsaCard.setLayout(new BorderLayout(0, 8));
        dsaCard.setBorder(new EmptyBorder(14, 16, 14, 16));
        JLabel dsaTitle = new JLabel("Core Data Structures & Algorithms Implemented");
        dsaTitle.setFont(dsaTitle.getFont().deriveFont(Font.BOLD, 15f));

        DefaultTableModel dsaModel = new DefaultTableModel(
                new String[]{"Component", "Purpose in TextSearch", "Time Complexity", "Space Complexity"}, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        dsaModel.addRow(new Object[]{"InvertedIndex + CustomHashMap", "Term-to-posting lookup & metadata storage", "O(1) avg lookup", "O(V + P)"});
        dsaModel.addRow(new Object[]{"PostingLinkedList", "Sorted docId nodes with frequency & token positions", "O(P) insert/delete", "O(P + positions)"});
        dsaModel.addRow(new Object[]{"Trie (Prefix Tree)", "Real-time autocomplete, prefix & wildcard (*, ?) matching", "O(L) prefix match", "O(total chars)"});
        dsaModel.addRow(new Object[]{"KMPMatcher (LPS Array)", "Exact phrase matching without text backtracking", "O(n + m)", "O(m)"});
        dsaModel.addRow(new Object[]{"RabinKarpMatcher", "Rolling hash phrase matching with collision verification", "O(n + m) avg", "O(1)"});
        dsaModel.addRow(new Object[]{"LevenshteinDistance", "DP edit distance for fuzzy search & spelling suggestions", "O(|a| * |b|)", "O(min(|a|, |b|))"});
        dsaModel.addRow(new Object[]{"BooleanExpressionEvaluator + CustomStack", "Shunting-Yard infix-to-postfix & CustomHashSet algebra", "O(T + K * |D|)", "O(T + |U|)"});
        dsaModel.addRow(new Object[]{"TfIdfCalculator", "Log-normalized TF * smoothed IDF relevance ranking", "O(|q|) per doc", "O(1)"});
        dsaModel.addRow(new Object[]{"MergeSort / QuickSort", "Stable & in-place sorting of search results", "O(n log n)", "O(n) / O(log n)"});
        dsaModel.addRow(new Object[]{"MinHeap (Priority Queue)", "Top-K highest-scoring document selection", "O(N log K)", "O(K)"});

        JTable dsaTable = new JTable(dsaModel);
        dsaTable.setFillsViewportHeight(true);
        JScrollPane dsaScroll = new JScrollPane(dsaTable);
        dsaScroll.setPreferredSize(new Dimension(0, 260));
        dsaCard.add(dsaTitle, BorderLayout.NORTH);
        dsaCard.add(dsaScroll, BorderLayout.CENTER);

        // Shortcuts Card
        RoundedPanel shortcuts = new RoundedPanel(14, true);
        shortcuts.setLayout(new BorderLayout(0, 6));
        shortcuts.setBorder(new EmptyBorder(14, 16, 14, 16));
        shortcuts.setMaximumSize(new Dimension(Integer.MAX_VALUE, 130));
        JLabel scTitle = new JLabel("Keyboard Shortcuts");
        scTitle.setFont(scTitle.getFont().deriveFont(Font.BOLD, 14f));
        JLabel scText = new JLabel("<html>Ctrl+F / Ctrl+K: Focus Search  |  Ctrl+O: Import Files  |  Ctrl+B: Toggle Sidebar  |  Ctrl+1..8: Switch Pages  |  F5: Refresh Page</html>");
        scText.setForeground(ThemeManager.mutedTextColor());
        shortcuts.add(scTitle, BorderLayout.NORTH);
        shortcuts.add(scText, BorderLayout.CENTER);

        content.add(overview);
        content.add(Box.createVerticalStrut(12));
        content.add(dsaCard);
        content.add(Box.createVerticalStrut(12));
        content.add(shortcuts);

        JScrollPane scroll = new JScrollPane(content);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(16);

        add(title, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        // Static documentation view
    }
}
