package com.textsearch.ui.pages;

import com.textsearch.config.ThemeManager;
import com.textsearch.controllers.BackendAppController;
import com.textsearch.models.SearchHistoryEntry;
import com.textsearch.models.SearchMode;
import com.textsearch.services.BackendExportService;
import com.textsearch.ui.FrontendMainWindow;
import com.textsearch.ui.components.EmptyStatePanel;
import com.textsearch.ui.components.IconFactory;
import com.textsearch.ui.components.RoundedPanel;
import com.textsearch.ui.components.ToastNotification;
import com.textsearch.utils.FormatUtils;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.nio.file.Path;
import java.util.List;

/**
 * Persistent Search History page with filtering, re-execution, deletion, and CSV export.
 */
public class FrontendSearchHistoryPage extends JPanel implements FrontendRefreshablePage {
    private final BackendAppController controller;
    private final FrontendMainWindow mainFrame;

    private final JTextField filterField = new JTextField(20);
    private final JComboBox<String> modeFilter = new JComboBox<>();

    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"ID", "Timestamp", "Search Query", "Mode", "Results", "Execution Time"}, 0) {
        public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);
    private final JPanel container = new JPanel(new CardLayout());
    private List<SearchHistoryEntry> entries = List.of();

    public FrontendSearchHistoryPage(BackendAppController controller, FrontendMainWindow mainFrame) {
        this.controller = controller;
        this.mainFrame = mainFrame;

        setLayout(new BorderLayout(0, 12));
        setBorder(new EmptyBorder(20, 24, 16, 24));
        setOpaque(false);

        modeFilter.addItem("All");
        for (SearchMode m : SearchMode.values()) {
            modeFilter.addItem(m.getDisplayName());
        }

        // Header & Filter bar
        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.setOpaque(false);
        JLabel title = new JLabel("Search History");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 24f));

        RoundedPanel bar = new RoundedPanel(14, true);
        bar.setLayout(new BorderLayout(10, 0));
        bar.setBorder(new EmptyBorder(10, 12, 10, 12));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setOpaque(false);
        filterField.putClientProperty("JTextField.placeholderText", "Filter past queries...");
        filterField.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { refreshData(); }
            public void removeUpdate(DocumentEvent e) { refreshData(); }
            public void changedUpdate(DocumentEvent e) { refreshData(); }
        });
        modeFilter.addActionListener(e -> refreshData());
        left.add(new JLabel("Query:"));
        left.add(filterField);
        left.add(new JLabel("Mode:"));
        left.add(modeFilter);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        right.setOpaque(false);
        JButton repeatBtn = new JButton("Repeat Search", IconFactory.createThemeAware(IconFactory.Kind.SEARCH, 14));
        repeatBtn.addActionListener(e -> repeatSelected());

        JButton exportBtn = new JButton("Export CSV", IconFactory.createThemeAware(IconFactory.Kind.EXPORT, 14));
        exportBtn.addActionListener(e -> exportHistory());

        JButton deleteBtn = new JButton("Delete Entry", IconFactory.createThemeAware(IconFactory.Kind.TRASH, 14));
        deleteBtn.addActionListener(e -> deleteSelected());

        JButton clearBtn = new JButton("Clear All");
        clearBtn.addActionListener(e -> clearAll());

        right.add(repeatBtn);
        right.add(exportBtn);
        right.add(deleteBtn);
        right.add(clearBtn);

        bar.add(left, BorderLayout.WEST);
        bar.add(right, BorderLayout.EAST);

        top.add(title, BorderLayout.NORTH);
        top.add(bar, BorderLayout.CENTER);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        table.getColumnModel().getColumn(0).setMaxWidth(54);
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    repeatSelected();
                }
            }
        });

        JScrollPane tableScroll = new JScrollPane(table);
        tableScroll.setBorder(BorderFactory.createLineBorder(ThemeManager.borderColor()));

        EmptyStatePanel empty = new EmptyStatePanel(
                IconFactory.Kind.HISTORY,
                "No search history recorded",
                "Run searches in the Search Engine page and they will automatically appear here with execution metrics.",
                "Open Search Engine",
                () -> mainFrame.navigateTo("Search")
        );

        container.setOpaque(false);
        container.add(empty, "EMPTY");
        container.add(tableScroll, "TABLE");

        add(top, BorderLayout.NORTH);
        add(container, BorderLayout.CENTER);
    }

    private void repeatSelected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= entries.size()) {
            ToastNotification.show(mainFrame, "Select a history entry to repeat.", ToastNotification.Level.INFO);
            return;
        }
        SearchHistoryEntry entry = entries.get(row);
        mainFrame.openAndSearch(entry.query(), SearchMode.fromString(entry.mode()));
    }

    private void deleteSelected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= entries.size()) {
            ToastNotification.show(mainFrame, "Select a history entry to delete.", ToastNotification.Level.INFO);
            return;
        }
        SearchHistoryEntry entry = entries.get(row);
        try {
            controller.getSearchService().deleteHistoryEntry(entry.id());
            refreshData();
            controller.notifyDataChanged();
            ToastNotification.show(mainFrame, "Deleted history entry.", ToastNotification.Level.SUCCESS);
        } catch (Exception ex) {
            ToastNotification.show(mainFrame, "Delete failed: " + ex.getMessage(), ToastNotification.Level.ERROR);
        }
    }

    private void clearAll() {
        int choice = JOptionPane.showConfirmDialog(mainFrame,
                "Clear all search history and keyword statistics?",
                "Confirm Clear History", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice != JOptionPane.YES_OPTION) return;
        try {
            controller.getSearchService().clearHistory();
            refreshData();
            controller.notifyDataChanged();
            ToastNotification.show(mainFrame, "Search history cleared.", ToastNotification.Level.SUCCESS);
        } catch (Exception ex) {
            ToastNotification.show(mainFrame, "Clear failed: " + ex.getMessage(), ToastNotification.Level.ERROR);
        }
    }

    private void exportHistory() {
        if (entries.isEmpty()) {
            ToastNotification.show(mainFrame, "No history entries to export.", ToastNotification.Level.INFO);
            return;
        }
        try {
            Path path = BackendExportService.exportSearchHistory(entries, null);
            ToastNotification.show(mainFrame, "Exported history: " + path.getFileName(), ToastNotification.Level.SUCCESS);
        } catch (Exception ex) {
            ToastNotification.show(mainFrame, "Export failed: " + ex.getMessage(), ToastNotification.Level.ERROR);
        }
    }

    @Override
    public void refreshData() {
        String qFilter = filterField.getText();
        String mFilter = (String) modeFilter.getSelectedItem();
        new SwingWorker<List<SearchHistoryEntry>, Void>() {
            @Override
            protected List<SearchHistoryEntry> doInBackground() throws Exception {
                return controller.getSearchService().getHistory(qFilter, mFilter, 500);
            }

            @Override
            protected void done() {
                try {
                    entries = get();
                    model.setRowCount(0);
                    for (SearchHistoryEntry e : entries) {
                        model.addRow(new Object[]{
                                e.id(),
                                e.createdAt(),
                                e.query(),
                                e.mode(),
                                e.resultCount(),
                                FormatUtils.formatDurationMs(e.executionTimeMs())
                        });
                    }
                    ((CardLayout) container.getLayout()).show(container, entries.isEmpty() ? "EMPTY" : "TABLE");
                } catch (Exception ex) {
                    ToastNotification.show(mainFrame, "Failed loading history: " + ex.getMessage(), ToastNotification.Level.ERROR);
                }
            }
        }.execute();
    }
}
