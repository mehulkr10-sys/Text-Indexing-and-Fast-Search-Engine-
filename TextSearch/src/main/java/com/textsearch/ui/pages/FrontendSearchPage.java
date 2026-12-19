package com.textsearch.ui.pages;

import com.textsearch.algorithms.KMPMatcher;
import com.textsearch.config.ThemeManager;
import com.textsearch.controllers.BackendAppController;
import com.textsearch.models.*;
import com.textsearch.services.BackendExportService;
import com.textsearch.ui.FrontendMainWindow;
import com.textsearch.ui.components.*;
import com.textsearch.utils.FormatUtils;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultHighlighter;
import java.awt.*;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.*;
import java.util.List;

/**
 * Google-style Search Results page featuring upper-left wordmark + horizontal pill search bar,
 * orange-underlined mode tabs, collapsible Tools/filters bar, clean clickable result cards
 * with #FF781F orange titles, inline preview pane with keyword highlighting, and pagination.
 */
public class FrontendSearchPage extends JPanel implements FrontendRefreshablePage {
    private final BackendAppController controller;
    private final FrontendMainWindow mainFrame;
    private final JTextArea overview = new JTextArea(4, 40);
    private final JScrollPane overviewScroll = new JScrollPane(overview);
    private SwingWorker<com.textsearch.ai.GroundedAnswers.Answer,String> overviewTask;
    private final JPanel overviewSources = new JPanel(new FlowLayout(FlowLayout.LEFT));
    private String resultQuery = "";
    private long searchGeneration;
    private final JCheckBox personalize = new JCheckBox("Boost favorites and recent opens");
    private final JCheckBox liveSearch = new JCheckBox("Search while typing");

    // Header: logo on left + horizontal pill search bar
    private final PillSearchBar searchBar = new PillSearchBar(42, true);

    // Google-style horizontal search mode tabs
    private final Map<SearchMode, ModeTabButton> modeTabs = new LinkedHashMap<>();
    private SearchMode activeMode = SearchMode.ALL_WORDS;

    // Collapsible Tools & Filters bar
    private final JToggleButton toolsToggleBtn = new JToggleButton("Tools",
            IconFactory.createThemeAware(IconFactory.Kind.SLIDERS, 14));
    private final JPanel toolsBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
    private final JComboBox<String> fileTypeFilter = new JComboBox<>(
            com.textsearch.services.DocumentExtractor.fileTypeFilters());
    private final JTextField docNameFilter = new JTextField(11);
    private final JTextField dateFromFilter = new JTextField(9);
    private final JComboBox<DocTargetItem> targetDocBox = new JComboBox<>();
    private final JComboBox<SearchQueryOptions.SortField> sortFieldBox =
            new JComboBox<>(SearchQueryOptions.SortField.values());
    private final JToggleButton sortDirBtn = new JToggleButton("Desc");
    private final JComboBox<SearchQueryOptions.SortAlgorithm> sortAlgoBox =
            new JComboBox<>(SearchQueryOptions.SortAlgorithm.values());
    private final JCheckBox rabinKarpCheck = new JCheckBox("Rabin-Karp Phrase");

    // Metrics + Spelling bar
    private final JLabel metricsLabel = new JLabel("Enter a query above to search.");
    private final JPanel spellingBanner = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));

    // Results list + Preview split
    private final DefaultListModel<SearchHit> resultsListModel = new DefaultListModel<>();
    private final JList<SearchHit> resultsList = new JList<>(resultsListModel);
    private final JPanel resultsContainer = new JPanel(new CardLayout());

    private final RoundedPanel previewCard = new RoundedPanel(12, true);
    private final JTextArea previewArea = new JTextArea();
    private final JLabel previewMetaLabel = new JLabel("Select a result to preview");
    private final JButton openOriginalBtn = new JButton("Open Original",
            IconFactory.createThemeAware(IconFactory.Kind.OPEN_FILE, 14));

    // Pagination
    private final JPanel paginationPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
    private final JComboBox<Integer> pageSizeBox = new JComboBox<>(new Integer[]{10, 20, 50, 100});

    private int currentPage = 1;
    private int totalPages = 1;
    private SearchResponse lastResponse;
    private DocumentRecord selectedPreviewDoc;

    private record DocTargetItem(Long id, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    public FrontendSearchPage(BackendAppController controller, FrontendMainWindow mainFrame) {
        this.controller = controller;
        this.mainFrame = mainFrame;
        this.activeMode = controller.getSettings().defaultSearchMode();

        setLayout(new BorderLayout());
        setBackground(ThemeManager.surfaceBackground());

        add(buildGoogleHeader(), BorderLayout.NORTH);
        add(buildMainResultsSplit(), BorderLayout.CENTER);
        add(buildFooterPagination(), BorderLayout.SOUTH);

        wireEvents();
        setMode(activeMode, false);
    }

    private JPanel buildGoogleHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(ThemeManager.surfaceBackground());
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, ThemeManager.borderColor()));

        // Row 1: Upper-left TextSearch logo + horizontal PillSearchBar
        JPanel searchRow = new JPanel(new BorderLayout(18, 0));
        searchRow.setOpaque(false);
        searchRow.setBorder(new EmptyBorder(14, 24, 10, 24));

        BrandWordmark compactLogo = new BrandWordmark(22f, false);
        compactLogo.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        compactLogo.setToolTipText("Return to TextSearch Home");
        compactLogo.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                mainFrame.navigateTo("Home");
            }
        });

        JPanel barWrap = new JPanel(new BorderLayout());
        barWrap.setOpaque(false);
        barWrap.setMaximumSize(new Dimension(740, 44));
        barWrap.setPreferredSize(new Dimension(680, 44));
        barWrap.add(searchBar, BorderLayout.WEST);
        barWrap.add(new VoiceButton(searchBar::setText),BorderLayout.EAST);

        searchRow.add(compactLogo, BorderLayout.WEST);
        searchRow.add(barWrap, BorderLayout.CENTER);

        // Row 2: Mode Tabs + Tools / Export buttons
        JPanel tabsRow = new JPanel(new BorderLayout());
        tabsRow.setOpaque(false);
        tabsRow.setBorder(new EmptyBorder(0, 24, 0, 24));

        JPanel tabsLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 2, 0));
        tabsLeft.setOpaque(false);
        for (SearchMode m : SearchMode.values()) {
            ModeTabButton tab = new ModeTabButton(m);
            tab.addActionListener(e -> setMode(m, !searchBar.getText().isBlank()));
            modeTabs.put(m, tab);
            tabsLeft.add(tab);
        }

        JPanel tabsRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        tabsRight.setOpaque(false);
        ThemeManager.styleSecondaryButton(toolsToggleBtn);
        toolsToggleBtn.setToolTipText("Show or hide search filters & sorting");
        toolsToggleBtn.addActionListener(e -> {
            toolsBar.setVisible(toolsToggleBtn.isSelected());
            revalidate();
        });

        JButton exportBtn = new JButton("Export CSV", IconFactory.createThemeAware(IconFactory.Kind.EXPORT, 14));
        ThemeManager.styleSecondaryButton(exportBtn);
        exportBtn.addActionListener(e -> exportResults());

        tabsRight.add(toolsToggleBtn);
        tabsRight.add(exportBtn);

        tabsRow.add(tabsLeft, BorderLayout.CENTER);
        tabsRow.add(tabsRight, BorderLayout.EAST);

        // Row 3: Collapsible Tools / Filters strip
        toolsBar.setBackground(ThemeManager.subtleSurfaceBackground());
        toolsBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, ThemeManager.borderColor()),
                new EmptyBorder(4, 20, 4, 20)
        ));
        toolsBar.setVisible(false);

        docNameFilter.putClientProperty("JTextField.placeholderText", "Filename...");
        dateFromFilter.putClientProperty("JTextField.placeholderText", "YYYY-MM-DD");
        targetDocBox.setPreferredSize(new Dimension(170, 28));
        ThemeManager.styleSecondaryButton(sortDirBtn);
        sortDirBtn.addActionListener(e -> {
            sortDirBtn.setText(sortDirBtn.isSelected() ? "Asc" : "Desc");
            if (!searchBar.getText().isBlank()) executeSearch(1, false);
        });

        JButton clearFiltersBtn = new JButton("Reset");
        ThemeManager.styleSecondaryButton(clearFiltersBtn);
        clearFiltersBtn.addActionListener(e -> resetFilters());

        toolsBar.add(new JLabel("Type:"));
        toolsBar.add(fileTypeFilter);
        toolsBar.add(new JLabel("Name:"));
        toolsBar.add(docNameFilter);
        toolsBar.add(new JLabel("From:"));
        toolsBar.add(dateFromFilter);
        toolsBar.add(new JLabel("Scope:"));
        toolsBar.add(targetDocBox);
        toolsBar.add(new JLabel("Sort:"));
        toolsBar.add(sortFieldBox);
        toolsBar.add(sortDirBtn);
        toolsBar.add(sortAlgoBox);
        toolsBar.add(rabinKarpCheck);
        toolsBar.add(clearFiltersBtn);
        toolsBar.add(personalize);
        toolsBar.add(liveSearch);
        personalize.addActionListener(e -> {
            if (!searchBar.getText().isBlank()) executeSearch(1, false);
        });

        JPanel southStack = new JPanel(new BorderLayout());
        southStack.setOpaque(false);
        southStack.add(tabsRow, BorderLayout.NORTH);
        southStack.add(toolsBar, BorderLayout.SOUTH);

        header.add(searchRow, BorderLayout.NORTH);
        header.add(southStack, BorderLayout.SOUTH);
        return header;
    }

    private JPanel buildMainResultsSplit() {
        JPanel center = new JPanel(new BorderLayout(0, 8));
        center.setOpaque(false);
        center.setBorder(new EmptyBorder(10, 24, 8, 24));

        // Metrics + Spelling bar
        JPanel metaBar = new JPanel(new BorderLayout(8, 4));
        metaBar.setOpaque(false);
        metricsLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12.5f > 12 ? 12 : 12));
        metricsLabel.setForeground(ThemeManager.mutedTextColor());
        spellingBanner.setOpaque(false);
        spellingBanner.setVisible(false);
        metaBar.add(metricsLabel, BorderLayout.NORTH);
        JPanel aiPanel = new JPanel(new BorderLayout());
        JPanel overviewTools = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton generate = new JButton("Generate AI overview");
        generate.addActionListener(e -> generateOverview());
        overviewTools.add(generate);
        JButton collapse = new JButton("Show / hide");
        collapse.addActionListener(e -> overviewScroll.setVisible(!overviewScroll.isVisible()));
        overviewTools.add(collapse);
        JButton follow = new JButton("Ask follow-up");
        follow.addActionListener(e -> { mainFrame.navigateTo("AI"); mainFrame.aiWorkspace().followUp(resultQuery); });
        overviewTools.add(follow);
        JButton copy = new JButton("Copy overview");
        copy.addActionListener(e -> overview.copy());
        overviewTools.add(copy);
        JButton recent = new JButton("Recent documents");
        recent.addActionListener(e -> showRecentDocuments());
        overviewTools.add(recent);
        overview.setLineWrap(true); overview.setWrapStyleWord(true); overview.setEditable(false);
        overviewScroll.setVisible(false);
        aiPanel.add(overviewTools,BorderLayout.NORTH);
        aiPanel.add(overviewScroll,BorderLayout.CENTER);
        aiPanel.add(overviewSources, BorderLayout.SOUTH);
        metaBar.add(aiPanel, BorderLayout.CENTER);
        metaBar.add(spellingBanner, BorderLayout.SOUTH);

        // Results List (Google-style clean items)
        resultsList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        resultsList.setBackground(ThemeManager.surfaceBackground());
        resultsList.setCellRenderer(new SearchResultCellRenderer());
        resultsList.setFixedCellHeight(-1);

        JScrollPane listScroll = new JScrollPane(resultsList);
        listScroll.setBorder(BorderFactory.createLineBorder(ThemeManager.borderColor()));
        listScroll.getVerticalScrollBar().setUnitIncrement(16);

        EmptyStatePanel empty = new EmptyStatePanel(
                IconFactory.Kind.SEARCH,
                "No matching documents found",
                "Try different keywords, switch search modes above, or check your active filters.",
                "Back to Home",
                () -> mainFrame.navigateTo("Home")
        );

        resultsContainer.setOpaque(false);
        resultsContainer.add(empty, "EMPTY");
        resultsContainer.add(listScroll, "LIST");
        ((CardLayout) resultsContainer.getLayout()).show(resultsContainer, "EMPTY");

        // Right: Document Preview Card
        previewCard.setLayout(new BorderLayout(0, 8));
        previewCard.setBorder(new EmptyBorder(12, 14, 12, 14));

        JPanel previewHead = new JPanel(new BorderLayout(8, 0));
        previewHead.setOpaque(false);
        previewMetaLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        openOriginalBtn.setEnabled(false);
        ThemeManager.styleSecondaryButton(openOriginalBtn);
        openOriginalBtn.addActionListener(e -> openOriginalSelected());
        previewHead.add(previewMetaLabel, BorderLayout.CENTER);
        previewHead.add(openOriginalBtn, BorderLayout.EAST);

        previewArea.setEditable(false);
        previewArea.setLineWrap(true);
        previewArea.setWrapStyleWord(true);
        previewArea.setBorder(new EmptyBorder(8, 8, 8, 8));
        JScrollPane previewScroll = new JScrollPane(previewArea);
        previewScroll.setBorder(BorderFactory.createLineBorder(ThemeManager.borderColor()));
        previewScroll.getVerticalScrollBar().setUnitIncrement(16);

        previewCard.add(previewHead, BorderLayout.NORTH);
        previewCard.add(previewScroll, BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, resultsContainer, previewCard);
        split.setResizeWeight(0.58);
        split.setDividerLocation(680);
        split.setBorder(null);
        split.setOpaque(false);

        center.add(metaBar, BorderLayout.NORTH);
        center.add(split, BorderLayout.CENTER);
        return center;
    }

    private JPanel buildFooterPagination() {
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, ThemeManager.borderColor()),
                new EmptyBorder(6, 24, 6, 24)
        ));

        paginationPanel.setOpaque(false);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        right.setOpaque(false);
        JLabel perPageLbl = new JLabel("Results per page:");
        perPageLbl.setForeground(ThemeManager.mutedTextColor());
        pageSizeBox.setSelectedItem(20);
        pageSizeBox.addActionListener(e -> {
            if (lastResponse != null && !searchBar.getText().isBlank()) {
                executeSearch(1, false);
            }
        });
        right.add(perPageLbl);
        right.add(pageSizeBox);

        footer.add(paginationPanel, BorderLayout.CENTER);
        footer.add(right, BorderLayout.EAST);
        return footer;
    }

    private void wireEvents() {
        searchBar.setSuggestionProvider(text ->
                controller.getSearchService().getAutocompleteSuggestions(text, 8));
        searchBar.setOnSearch(q -> executeSearch(1, true));
        searchBar.setOnSettledInput(q -> {
            if (liveSearch.isSelected() && !q.isBlank()) executeSearch(1, false);
        });
        searchBar.setOnTextCleared(() -> {
            searchGeneration++;
            if (overviewTask != null) overviewTask.cancel(true);
            lastResponse = null;
            resultQuery = "";
            overviewScroll.setVisible(false);
            clearOverviewSources();
            mainFrame.setBusy(false, "Ready");
            resultsListModel.clear();
            previewArea.setText("");
            previewMetaLabel.setText("Select a result to preview");
            metricsLabel.setText("Enter a query above to search.");
            ((CardLayout) resultsContainer.getLayout()).show(resultsContainer, "EMPTY");
        });

        resultsList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                SearchHit selected = resultsList.getSelectedValue();
                if (selected != null) {
                    showPreview(selected);
                }
            }
        });

        fileTypeFilter.addActionListener(e -> {
            if (lastResponse != null && !searchBar.getText().isBlank()) executeSearch(1, false);
        });
        sortFieldBox.addActionListener(e -> {
            if (lastResponse != null && !searchBar.getText().isBlank()) executeSearch(1, false);
        });
        sortAlgoBox.addActionListener(e -> {
            if (lastResponse != null && !searchBar.getText().isBlank()) executeSearch(1, false);
        });
    }

    private void setMode(SearchMode mode, boolean reRun) {
        this.activeMode = mode;
        for (var entry : modeTabs.entrySet()) {
            entry.getValue().setActive(entry.getKey() == mode);
        }
        if (reRun) {
            executeSearch(1, true);
        }
    }

    public void runProgrammaticSearch(String query, SearchMode mode, String fileType, boolean showTools) {
        searchBar.setText(query);
        if (fileType != null) {
            fileTypeFilter.setSelectedItem(fileType);
        }
        toolsToggleBtn.setSelected(showTools);
        toolsBar.setVisible(showTools);
        setMode(mode != null ? mode : controller.getSettings().defaultSearchMode(), false);
        executeSearch(1, true);
    }

    public void focusQueryField() {
        searchBar.focusInput();
    }

    private void executeSearch(int page, boolean recordHistory) {
        String q = searchBar.getText().trim();
        if (q.isEmpty()) {
            ToastNotification.show(mainFrame, "Enter a search query first.", ToastNotification.Level.INFO);
            return;
        }
        DocTargetItem target = (DocTargetItem) targetDocBox.getSelectedItem();
        Long targetDocId = target != null ? target.id() : null;
        int pageSize = pageSizeBox.getSelectedItem() instanceof Integer i ? i : 20;

        SearchQueryOptions opts = new SearchQueryOptions(
                q,
                activeMode,
                (String) fileTypeFilter.getSelectedItem(),
                docNameFilter.getText(),
                dateFromFilter.getText(),
                "",
                targetDocId,
                (SearchQueryOptions.SortField) sortFieldBox.getSelectedItem(),
                sortDirBtn.isSelected(),
                (SearchQueryOptions.SortAlgorithm) sortAlgoBox.getSelectedItem(),
                rabinKarpCheck.isSelected(),
                2,
                page,
                pageSize,
                controller.getSettings().maxSearchResults()
        );

        boolean boost = personalize.isSelected() && opts.sortField() == SearchQueryOptions.SortField.RELEVANCE
                && !opts.sortAscending();
        long generation=++searchGeneration;
        if (overviewTask!=null) overviewTask.cancel(true);
        overviewScroll.setVisible(false);
        clearOverviewSources();
        overview.setText("");
        lastResponse=null;
        mainFrame.setBusy(true, "Searching...");
        new SwingWorker<SearchResponse, Void>() {
            @Override
            protected SearchResponse doInBackground() throws Exception {
                var response = controller.getSearchService().executeSearch(opts, recordHistory);
                if (!boost || response.errorMessage() != null) return response;
                var activity = new com.textsearch.repositories.DocumentActivityRepository(controller.getDatabaseManager()).load();
                return com.textsearch.services.PersonalizedRanking.apply(response, activity, pageSize, System.currentTimeMillis());
            }

            @Override
            protected void done() {
                if (generation!=searchGeneration) return;
                mainFrame.setBusy(false, "Ready");
                try {
                    resultQuery=q;
                    renderResponse(get());
                } catch (Exception ex) {
                    ToastNotification.show(mainFrame, "Search error: " + ex.getMessage(), ToastNotification.Level.ERROR);
                }
            }
        }.execute();
    }

    private void showRecentDocuments() {
        new SwingWorker<List<DocumentRecord>, Void>() {
            protected List<DocumentRecord> doInBackground() throws Exception {
                return controller.getDocumentService().getRecentDocuments(10);
            }
            protected void done() {
                try {
                    var docs = get();
                    if (docs.isEmpty()) { JOptionPane.showMessageDialog(FrontendSearchPage.this, "Import documents to see them here."); return; }
                    var names = docs.stream().map(DocumentRecord::name).toArray(String[]::new);
                    var list = new JList<>(names);
                    list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
                    list.setSelectedIndex(0);
                    if (JOptionPane.showConfirmDialog(FrontendSearchPage.this, new JScrollPane(list), "Recently added documents",
                            JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION && list.getSelectedIndex() >= 0) {
                        var document = docs.get(list.getSelectedIndex());
                        new SwingWorker<Void, Void>() {
                            protected Void doInBackground() throws Exception {
                                controller.getDocumentService().openOriginalDocument(document);
                                new com.textsearch.repositories.DocumentActivityRepository(controller.getDatabaseManager()).opened(document.id());
                                return null;
                            }
                            protected void done() {
                                try { get(); } catch (Exception failure) { JOptionPane.showMessageDialog(FrontendSearchPage.this, failure.getMessage()); }
                            }
                        }.execute();
                    }
                } catch (Exception failure) { JOptionPane.showMessageDialog(FrontendSearchPage.this, failure.getMessage()); }
            }
        }.execute();
    }

    private void generateOverview() {
        if(lastResponse==null || lastResponse.pageHits().isEmpty()) return;
        var provider=mainFrame.aiWorkspace().overviewProvider();
        if(provider==null) return;
        if(overviewTask!=null) overviewTask.cancel(true);
        var evidence=lastResponse.pageHits().stream().limit(5).map(h -> new com.textsearch.ai.SemanticSearch.Result(
                h.document().id(),h.document().name(),h.document().filePath(),h.snippet(),-1,0,h.score(),"Keyword")).toList();
        String query=resultQuery;
        clearOverviewSources();
        overview.setText("Generating overview…");
        overviewScroll.setVisible(true);
        overviewTask=new SwingWorker<>() {
            private boolean draft;
            protected com.textsearch.ai.GroundedAnswers.Answer doInBackground() throws Exception {
                return new com.textsearch.ai.GroundedAnswers().answer(provider,query,"",evidence,this::publish);
            }
            protected void process(List<String> fragments) {
                if (overviewTask != this || isDone()) return;
                if (!draft) { overview.setText("Draft — checking citations…\n\n"); draft = true; }
                for (String fragment : fragments) overview.append(fragment);
            }
            protected void done() {
                if(isCancelled() || overviewTask!=this) return;
                try {
                    var answer = get();
                    overview.setText(answer.text());
                    for (var citation : answer.citations()) overviewSources.add(PassagePreview.button(controller, FrontendSearchPage.this, citation));
                    overviewSources.revalidate();
                    overviewSources.repaint();
                } catch(Exception ex) { overview.setText("AI overview unavailable: "+ex.getMessage()); }
                overview.setCaretPosition(0);
            }
        };
        overviewTask.execute();
    }

    private void clearOverviewSources() {
        overviewSources.removeAll();
        overviewSources.revalidate();
        overviewSources.repaint();
    }

    private void renderResponse(SearchResponse resp) {
        this.lastResponse = resp;
        this.currentPage = resp.currentPage();
        this.totalPages = resp.totalPages();

        if (resp.errorMessage() != null) {
            metricsLabel.setText("Query syntax error: " + resp.errorMessage());
            ToastNotification.show(mainFrame, resp.errorMessage(), ToastNotification.Level.WARNING);
            resultsListModel.clear();
            ((CardLayout) resultsContainer.getLayout()).show(resultsContainer, "EMPTY");
            return;
        }

        metricsLabel.setText(String.format(
                "About %d result(s) (%s)  •  %d total keyword occurrence(s)  •  Mode: %s",
                resp.totalMatches(),
                FormatUtils.formatDurationMs(resp.executionTimeMs()),
                resp.totalOccurrences(),
                activeMode.getDisplayName()
        ));

        spellingBanner.removeAll();
        if (!resp.spellingSuggestions().isEmpty()) {
            JLabel lbl = new JLabel("Did you mean:");
            lbl.setForeground(ThemeManager.dangerColor());
            spellingBanner.add(lbl);
            for (String suggestion : resp.spellingSuggestions()) {
                JButton link = new JButton(suggestion);
                link.setContentAreaFilled(false);
                link.setBorderPainted(false);
                link.setForeground(ThemeManager.PRIMARY_ORANGE);
                link.setFont(new Font("Segoe UI", Font.BOLD | Font.ITALIC, 13));
                link.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                link.addActionListener(e -> {
                    searchBar.setText(suggestion);
                    executeSearch(1, true);
                });
                spellingBanner.add(link);
            }
            spellingBanner.setVisible(true);
        } else {
            spellingBanner.setVisible(false);
        }

        resultsListModel.clear();
        for (SearchHit hit : resp.pageHits()) {
            resultsListModel.addElement(hit);
        }

        CardLayout cl = (CardLayout) resultsContainer.getLayout();
        if (resp.pageHits().isEmpty()) {
            cl.show(resultsContainer, "EMPTY");
            previewArea.setText("");
            previewMetaLabel.setText("No document selected");
            openOriginalBtn.setEnabled(false);
            selectedPreviewDoc = null;
        } else {
            cl.show(resultsContainer, "LIST");
            resultsList.setSelectedIndex(0);
            showPreview(resp.pageHits().get(0));
        }

        rebuildPaginationButtons(resp.currentPage(), resp.totalPages());
    }

    private void rebuildPaginationButtons(int page, int pages) {
        paginationPanel.removeAll();
        JButton prev = new JButton("Previous");
        ThemeManager.styleSecondaryButton(prev);
        prev.setEnabled(page > 1);
        prev.addActionListener(e -> executeSearch(page - 1, false));
        paginationPanel.add(prev);

        int start = Math.max(1, page - 3);
        int end = Math.min(pages, start + 6);
        for (int p = start; p <= end; p++) {
            final int targetPage = p;
            JButton pBtn = new JButton(String.valueOf(p));
            if (p == page) {
                ThemeManager.stylePrimaryButton(pBtn);
            } else {
                ThemeManager.styleSecondaryButton(pBtn);
            }
            pBtn.addActionListener(e -> executeSearch(targetPage, false));
            paginationPanel.add(pBtn);
        }

        JButton next = new JButton("Next");
        ThemeManager.styleSecondaryButton(next);
        next.setEnabled(page < pages);
        next.addActionListener(e -> executeSearch(page + 1, false));
        paginationPanel.add(next);

        paginationPanel.revalidate();
        paginationPanel.repaint();
    }

    private void showPreview(SearchHit hit) {
        DocumentRecord doc = hit.document();
        selectedPreviewDoc = doc;
        previewMetaLabel.setText(String.format("%s  •  %s  •  %d words  •  Score %.3f",
                doc.name(), doc.displayType(), doc.wordCount(), hit.score()));
        openOriginalBtn.setEnabled(doc.filePath() != null && !doc.filePath().isBlank());

        String text = doc.body() == null ? "" : doc.body();
        previewArea.setText(text);
        previewArea.setCaretPosition(0);

        var highlighter = previewArea.getHighlighter();
        highlighter.removeAllHighlights();
        var painter = new DefaultHighlighter.DefaultHighlightPainter(ThemeManager.highlightColor());

        List<String> termsToHighlight = new ArrayList<>(hit.matchedTerms());
        if (termsToHighlight.isEmpty()) {
            termsToHighlight.addAll(controller.getSearchEngine().getPreprocessor().rawTokens(searchBar.getText()));
        }

        int firstMatchPos = -1;
        String lowerText = text.toLowerCase(Locale.ROOT);
        for (String term : termsToHighlight) {
            if (term == null || term.isBlank()) continue;
            List<Integer> positions = KMPMatcher.findAll(lowerText, term.toLowerCase(Locale.ROOT), false);
            for (int pos : positions) {
                if (firstMatchPos < 0 || pos < firstMatchPos) {
                    firstMatchPos = pos;
                }
                try {
                    highlighter.addHighlight(pos, Math.min(text.length(), pos + term.length()), painter);
                } catch (BadLocationException ignored) {
                }
            }
        }
        if (firstMatchPos >= 0) {
            previewArea.setCaretPosition(firstMatchPos);
        }
    }

    private void openOriginalSelected() {
        if (selectedPreviewDoc == null) return;
        try {
            controller.getDocumentService().openOriginalDocument(selectedPreviewDoc);
        } catch (Exception ex) {
            ToastNotification.show(mainFrame, ex.getMessage(), ToastNotification.Level.WARNING);
        }
    }

    private void resetFilters() {
        fileTypeFilter.setSelectedItem("All");
        docNameFilter.setText("");
        dateFromFilter.setText("");
        if (targetDocBox.getItemCount() > 0) targetDocBox.setSelectedIndex(0);
        sortFieldBox.setSelectedItem(SearchQueryOptions.SortField.RELEVANCE);
        sortDirBtn.setSelected(false);
        sortDirBtn.setText("Desc");
        rabinKarpCheck.setSelected(false);
        if (!searchBar.getText().isBlank()) {
            executeSearch(1, false);
        }
    }

    private void exportResults() {
        if (lastResponse == null || lastResponse.allHits().isEmpty()) {
            ToastNotification.show(mainFrame, "No search results available to export.", ToastNotification.Level.INFO);
            return;
        }
        try {
            Path exported = BackendExportService.exportSearchResults(searchBar.getText(), lastResponse.allHits(), null);
            ToastNotification.show(mainFrame, "Exported CSV: " + exported.getFileName(), ToastNotification.Level.SUCCESS);
        } catch (Exception ex) {
            ToastNotification.show(mainFrame, "Export failed: " + ex.getMessage(), ToastNotification.Level.ERROR);
        }
    }

    @Override
    public void refreshData() {
        setBackground(ThemeManager.surfaceBackground());
        resultsList.setBackground(ThemeManager.surfaceBackground());
        toolsBar.setBackground(ThemeManager.subtleSurfaceBackground());
        try {
            List<DocumentRecord> docs = controller.getDocumentService().getAllDocuments();
            DocTargetItem prev = (DocTargetItem) targetDocBox.getSelectedItem();
            targetDocBox.removeAllItems();
            targetDocBox.addItem(new DocTargetItem(null, "All Documents (" + docs.size() + ")"));
            for (DocumentRecord d : docs) {
                targetDocBox.addItem(new DocTargetItem(d.id(), d.name()));
            }
            if (prev != null && prev.id() != null) {
                for (int i = 0; i < targetDocBox.getItemCount(); i++) {
                    if (prev.id().equals(targetDocBox.getItemAt(i).id())) {
                        targetDocBox.setSelectedIndex(i);
                        break;
                    }
                }
            }
        } catch (SQLException ignored) {
        }
    }

    private static final class ModeTabButton extends JButton {
        private boolean active = false;

        ModeTabButton(SearchMode mode) {
            super(mode.getDisplayName());
            setFocusable(false);
            setContentAreaFilled(false);
            setBorder(new EmptyBorder(8, 12, 10, 12));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setActive(false);
        }

        void setActive(boolean active) {
            this.active = active;
            setForeground(active ? ThemeManager.PRIMARY_ORANGE : ThemeManager.mutedTextColor());
            setFont(new Font("Segoe UI", active ? Font.BOLD : Font.PLAIN, 13));
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (active) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setColor(ThemeManager.PRIMARY_ORANGE);
                g2.fillRect(8, getHeight() - 3, getWidth() - 16, 3);
                g2.dispose();
            }
        }
    }

    /**
     * Clean Google-style result cell: orange title, muted breadcrumb metadata, and wrapped snippet.
     */
    private static final class SearchResultCellRenderer implements ListCellRenderer<SearchHit> {
        private final JPanel panel = new JPanel(new BorderLayout(0, 4));
        private final JLabel titleLabel = new JLabel();
        private final JLabel metaLabel = new JLabel();
        private final JLabel snippetLabel = new JLabel();

        SearchResultCellRenderer() {
            panel.setOpaque(true);
            panel.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, ThemeManager.borderColor()),
                    new EmptyBorder(12, 16, 12, 16)
            ));
            titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 15));
            metaLabel.setFont(new Font("Segoe UI", Font.PLAIN, 11.5f > 11 ? 12 : 12));
            snippetLabel.setFont(new Font("Segoe UI", Font.PLAIN, 13));

            JPanel top = new JPanel(new BorderLayout(0, 2));
            top.setOpaque(false);
            top.add(titleLabel, BorderLayout.NORTH);
            top.add(metaLabel, BorderLayout.SOUTH);

            panel.add(top, BorderLayout.NORTH);
            panel.add(snippetLabel, BorderLayout.CENTER);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends SearchHit> list, SearchHit hit,
                                                      int index, boolean isSelected, boolean cellHasFocus) {
            DocumentRecord doc = hit.document();
            panel.setBackground(isSelected ? ThemeManager.accentSoftBg() : ThemeManager.surfaceBackground());
            panel.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, ThemeManager.borderColor()),
                    new EmptyBorder(12, 16, 12, 16)
            ));

            titleLabel.setText(doc.name());
            titleLabel.setForeground(ThemeManager.PRIMARY_ORANGE);

            metaLabel.setText(String.format("%s  •  %s  •  %d words  •  Score: %.3f  •  %d occurrence(s)",
                    doc.displayType(), FormatUtils.formatBytes(doc.fileSize()),
                    doc.wordCount(), hit.score(), hit.totalOccurrences()));
            metaLabel.setForeground(ThemeManager.mutedTextColor());

            String safeSnippet = escapeHtml(hit.snippet() == null ? "" : hit.snippet());
            snippetLabel.setText("<html><body style='width:520px'>" + safeSnippet + "</body></html>");
            snippetLabel.setForeground(ThemeManager.primaryTextColor());
            return panel;
        }

        private static String escapeHtml(String s) {
            return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        }
    }
}
