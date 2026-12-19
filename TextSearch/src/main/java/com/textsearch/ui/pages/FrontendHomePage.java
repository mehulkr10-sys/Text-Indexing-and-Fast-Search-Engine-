package com.textsearch.ui.pages;

import com.textsearch.config.ThemeManager;
import com.textsearch.controllers.BackendAppController;
import com.textsearch.models.IndexStats;
import com.textsearch.models.SearchHistoryEntry;
import com.textsearch.models.SearchMode;
import com.textsearch.ui.FrontendMainWindow;
import com.textsearch.ui.components.BrandWordmark;
import com.textsearch.ui.components.IconFactory;
import com.textsearch.ui.components.PillSearchBar;
import com.textsearch.ui.components.RoundedPanel;
import com.textsearch.ui.components.ToastNotification;
import com.textsearch.utils.FormatUtils;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;

/**
 * Google-inspired clean default homepage centered around the TextSearch wordmark and pill search bar.
 */
public class FrontendHomePage extends JPanel implements FrontendRefreshablePage {
    private final BackendAppController controller;
    private final FrontendMainWindow mainFrame;

    private final PillSearchBar searchBar = new PillSearchBar(50, true);
    private final JLabel subtitleLabel = new JLabel("Search smarter. Find faster. Understand deeper.");
    private final JButton searchActionBtn = new JButton("Search");
    private final JButton addDocsBtn = new JButton("Add Documents",
            IconFactory.createThemeAware(IconFactory.Kind.UPLOAD, 15));
    private final JToggleButton advancedToggleBtn = new JToggleButton("Advanced Search",
            IconFactory.createThemeAware(IconFactory.Kind.SLIDERS, 15));

    private final RoundedPanel advancedDrawer = new RoundedPanel(12, false);
    private final JComboBox<SearchMode> modeBox = new JComboBox<>(SearchMode.values());
    private final JComboBox<String> fileTypeBox = new JComboBox<>(
            com.textsearch.services.DocumentExtractor.fileTypeFilters());

    private final JPanel recentChipsPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 4));
    private final JPanel trySearchingPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 4));
    private final JLabel indexStatusLabel = new JLabel("Loading index status...");
    private final JPanel statusDot = new JPanel() {
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(indexHealthy ? ThemeManager.PRIMARY_ORANGE : ThemeManager.dangerColor());
            g2.fillOval(1, 3, 8, 8);
            g2.dispose();
        }
    };
    private boolean indexHealthy = true;

    public FrontendHomePage(BackendAppController controller, FrontendMainWindow mainFrame) {
        this.controller = controller;
        this.mainFrame = mainFrame;

        setLayout(new BorderLayout());
        setBackground(ThemeManager.surfaceBackground());

        // Centered Hero Stack
        JPanel centerWrapper = new JPanel(new GridBagLayout());
        centerWrapper.setOpaque(false);
        centerWrapper.setBorder(new EmptyBorder(24, 24, 24, 24));

        JPanel hero = new JPanel();
        hero.setOpaque(false);
        hero.setLayout(new BoxLayout(hero, BoxLayout.Y_AXIS));

        BrandWordmark wordmark = new BrandWordmark(48f, false);
        wordmark.setAlignmentX(Component.CENTER_ALIGNMENT);

        subtitleLabel.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        subtitleLabel.setForeground(ThemeManager.mutedTextColor());
        subtitleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        JPanel searchBarHolder = new JPanel(new BorderLayout());
        searchBarHolder.setOpaque(false);
        searchBarHolder.setMaximumSize(new Dimension(660, 52));
        searchBarHolder.setPreferredSize(new Dimension(640, 52));
        searchBarHolder.setAlignmentX(Component.CENTER_ALIGNMENT);
        searchBarHolder.add(searchBar, BorderLayout.CENTER);

        // Wire autocomplete (Trie + History)
        searchBar.setSuggestionProvider(text ->
                controller.getSearchService().getAutocompleteSuggestions(text, 8));
        searchBar.setOnSearch(this::submitSearch);

        // Action Buttons Row
        JPanel actionsRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        actionsRow.setOpaque(false);
        actionsRow.setAlignmentX(Component.CENTER_ALIGNMENT);

        ThemeManager.stylePrimaryButton(searchActionBtn);
        searchActionBtn.setPreferredSize(new Dimension(112, 36));
        searchActionBtn.setFont(new Font("Segoe UI", Font.BOLD, 13));
        searchActionBtn.addActionListener(e -> searchBar.triggerSearch());

        ThemeManager.styleSecondaryButton(addDocsBtn);
        addDocsBtn.setPreferredSize(new Dimension(148, 36));
        addDocsBtn.setToolTipText("Upload TXT, PDF, DOCX, CSV, MD, or HTML files (Ctrl+O)");
        addDocsBtn.addActionListener(e -> mainFrame.triggerFileImport());

        ThemeManager.styleSecondaryButton(advancedToggleBtn);
        advancedToggleBtn.setPreferredSize(new Dimension(154, 36));
        advancedToggleBtn.setToolTipText("Choose search mode and file type filter");
        advancedToggleBtn.addActionListener(e -> {
            advancedDrawer.setVisible(advancedToggleBtn.isSelected());
            revalidate();
            repaint();
        });

        actionsRow.add(searchActionBtn);
        actionsRow.add(addDocsBtn);
        actionsRow.add(advancedToggleBtn);

        // Compact Advanced Search Options Strip (collapsed by default)
        advancedDrawer.setLayout(new FlowLayout(FlowLayout.CENTER, 12, 8));
        advancedDrawer.setMaximumSize(new Dimension(620, 50));
        advancedDrawer.setAlignmentX(Component.CENTER_ALIGNMENT);
        advancedDrawer.setVisible(false);
        modeBox.setSelectedItem(controller.getSettings().defaultSearchMode());
        advancedDrawer.add(new JLabel("Search Mode:"));
        advancedDrawer.add(modeBox);
        advancedDrawer.add(new JLabel("File Type:"));
        advancedDrawer.add(fileTypeBox);

        // Recent Search Chips
        recentChipsPanel.setOpaque(false);
        recentChipsPanel.setMaximumSize(new Dimension(680, 44));
        recentChipsPanel.setAlignmentX(Component.CENTER_ALIGNMENT);

        // "Try searching" section with clickable suggestions
        trySearchingPanel.setOpaque(false);
        trySearchingPanel.setMaximumSize(new Dimension(720, 72));
        trySearchingPanel.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel tryLbl = new JLabel("Try searching:");
        tryLbl.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        tryLbl.setForeground(ThemeManager.mutedTextColor());
        trySearchingPanel.add(tryLbl);
        String[] suggestions = {
                "Artificial Intelligence", "Football", "Java Programming", "Space Exploration",
                "Game Development", "Machine Learning", "Computer Networks", "Indian History"
        };
        for (String term : suggestions) {
            JButton chip = new JButton(term);
            chip.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            chip.setBorder(new EmptyBorder(4, 10, 4, 10));
            ThemeManager.styleSecondaryButton(chip);
            chip.addActionListener(e -> {
                searchBar.setText(term);
                mainFrame.openAndSearch(term, SearchMode.ALL_WORDS, "All", false);
            });
            trySearchingPanel.add(chip);
        }

        // Small Index Status Indicator
        JPanel statusRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 0));
        statusRow.setOpaque(false);
        statusRow.setAlignmentX(Component.CENTER_ALIGNMENT);
        statusDot.setOpaque(false);
        statusDot.setPreferredSize(new Dimension(10, 14));
        indexStatusLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        indexStatusLabel.setForeground(ThemeManager.mutedTextColor());
        statusRow.add(statusDot);
        statusRow.add(indexStatusLabel);

        hero.add(wordmark);
        hero.add(Box.createVerticalStrut(6));
        hero.add(subtitleLabel);
        hero.add(Box.createVerticalStrut(26));
        hero.add(searchBarHolder);
        hero.add(Box.createVerticalStrut(18));
        hero.add(actionsRow);
        hero.add(Box.createVerticalStrut(10));
        hero.add(advancedDrawer);
        hero.add(Box.createVerticalStrut(10));
        hero.add(recentChipsPanel);
        hero.add(Box.createVerticalStrut(6));
        hero.add(trySearchingPanel);
        hero.add(Box.createVerticalStrut(12));
        hero.add(statusRow);

        centerWrapper.add(hero);

        add(centerWrapper, BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);
    }

    private JPanel buildFooter() {
        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(ThemeManager.subtleSurfaceBackground());
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, ThemeManager.borderColor()),
                new EmptyBorder(8, 22, 8, 22)
        ));

        JLabel left = new JLabel("TextSearch Desktop Engine  •  Local SQLite & Inverted Index");
        left.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        left.setForeground(ThemeManager.mutedTextColor());

        JPanel links = new JPanel(new FlowLayout(FlowLayout.RIGHT, 14, 0));
        links.setOpaque(false);

        JButton samplesLink = createFooterLink("Load Sample Corpus");
        samplesLink.addActionListener(e -> mainFrame.triggerSampleImport());

        JButton overviewLink = createFooterLink("Overview Dashboard");
        overviewLink.addActionListener(e -> mainFrame.navigateTo("Dashboard"));

        JButton aboutLink = createFooterLink("About");
        aboutLink.addActionListener(e -> mainFrame.navigateTo("About"));

        links.add(samplesLink);
        links.add(overviewLink);
        links.add(aboutLink);

        footer.add(left, BorderLayout.WEST);
        footer.add(links, BorderLayout.EAST);
        return footer;
    }

    private JButton createFooterLink(String text) {
        JButton btn = new JButton(text);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setForeground(ThemeManager.mutedTextColor());
        btn.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private void submitSearch(String query) {
        if (query == null || query.isBlank()) {
            ToastNotification.show(mainFrame, "Enter keywords or a query to search.", ToastNotification.Level.INFO);
            searchBar.focusInput();
            return;
        }
        SearchMode selectedMode = (SearchMode) modeBox.getSelectedItem();
        String selectedType = (String) fileTypeBox.getSelectedItem();
        mainFrame.openAndSearch(query, selectedMode, selectedType, advancedToggleBtn.isSelected());
    }

    public void focusSearchInput() {
        searchBar.focusInput();
    }

    @Override
    public void refreshData() {
        setBackground(ThemeManager.surfaceBackground());
        modeBox.setSelectedItem(controller.getSettings().defaultSearchMode());

        new SwingWorker<HomeSnapshot, Void>() {
            @Override
            protected HomeSnapshot doInBackground() throws Exception {
                IndexStats stats = controller.getIndexService().getStats();
                List<SearchHistoryEntry> recent = controller.getSearchService().getHistory(null, null, 5);
                return new HomeSnapshot(stats, recent);
            }

            @Override
            protected void done() {
                try {
                    HomeSnapshot s = get();
                    indexHealthy = s.stats.healthy();
                    statusDot.repaint();
                    if (s.stats.totalDocuments() == 0) {
                        indexStatusLabel.setText("0 documents indexed  •  Click 'Add Documents' or 'Load Sample Corpus' to begin");
                    } else {
                        indexStatusLabel.setText(String.format("%s documents indexed  •  %s unique keywords  •  %s",
                                FormatUtils.formatNumber(s.stats.totalDocuments()),
                                FormatUtils.formatNumber(s.stats.uniqueTerms()),
                                s.stats.healthy() ? "Ready" : "Index sync needed"));
                    }

                    recentChipsPanel.removeAll();
                    if (!s.recent.isEmpty()) {
                        JLabel lbl = new JLabel("Recent:");
                        lbl.setFont(new Font("Segoe UI", Font.PLAIN, 12));
                        lbl.setForeground(ThemeManager.mutedTextColor());
                        recentChipsPanel.add(lbl);

                        List<String> seen = new java.util.ArrayList<>();
                        for (SearchHistoryEntry entry : s.recent) {
                            if (seen.contains(entry.query()) || seen.size() >= 4) {
                                continue;
                            }
                            seen.add(entry.query());
                            JButton chip = new JButton(entry.query());
                            chip.setFont(new Font("Segoe UI", Font.PLAIN, 12));
                            chip.setBorder(new EmptyBorder(4, 10, 4, 10));
                            ThemeManager.styleSecondaryButton(chip);
                            chip.addActionListener(e -> {
                                searchBar.setText(entry.query());
                                mainFrame.openAndSearch(entry.query(), SearchMode.fromString(entry.mode()), "All", false);
                            });
                            recentChipsPanel.add(chip);
                        }
                    }
                    recentChipsPanel.revalidate();
                    recentChipsPanel.repaint();
                } catch (Exception ex) {
                    indexStatusLabel.setText("Ready");
                }
            }
        }.execute();
    }

    @Override
    public void updateUI() {
        super.updateUI();
        setBackground(ThemeManager.surfaceBackground());
        if (subtitleLabel != null) {
            subtitleLabel.setForeground(ThemeManager.mutedTextColor());
            indexStatusLabel.setForeground(ThemeManager.mutedTextColor());
            ThemeManager.stylePrimaryButton(searchActionBtn);
            ThemeManager.styleSecondaryButton(addDocsBtn);
            ThemeManager.styleSecondaryButton(advancedToggleBtn);
        }
    }

    private record HomeSnapshot(IndexStats stats, List<SearchHistoryEntry> recent) {
    }
}
