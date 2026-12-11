package com.textsearch.ui.components;

import com.textsearch.config.ThemeManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Google-inspired pill-shaped search input featuring an internal search icon,
 * dynamic clear button, orange primary search button, and real-time autocomplete popup.
 */
public class PillSearchBar extends JPanel {
    private final JTextField inputField = new JTextField();
    private final JButton clearBtn = new JButton();
    private final JButton searchBtn = new JButton("Search");
    private final JLabel iconLabel = new JLabel();
    private final JPopupMenu suggestionPopup = new JPopupMenu();
    private final Timer debounce = new Timer(220,e -> loadSuggestions());
    private SwingWorker<List<String>,Void> suggestionsTask;
    private Consumer<String> onSettledInput;

    private boolean focused = false;
    private Function<String, List<String>> suggestionProvider;
    private Consumer<String> onSearch;
    private Runnable onTextCleared;

    public PillSearchBar(int height, boolean showInlineSearchButton) {
        setOpaque(false);
        setLayout(new BorderLayout(8, 0));
        setPreferredSize(new Dimension(620, height));
        setMinimumSize(new Dimension(260, height));
        setBorder(new EmptyBorder(4, 14, 4, showInlineSearchButton ? 5 : 10));

        iconLabel.setIcon(IconFactory.create(IconFactory.Kind.SEARCH, 18, ThemeManager.mutedTextColor()));

        inputField.setBorder(null);
        inputField.setOpaque(false);
        inputField.setFont(new Font("Segoe UI", Font.PLAIN, height >= 48 ? 16 : 14));
        inputField.putClientProperty("JTextField.placeholderText",
                "Search documents, exact phrases, Boolean (AND / OR / NOT), or wildcards...");

        clearBtn.setIcon(IconFactory.create(IconFactory.Kind.CLEAR, 14, ThemeManager.mutedTextColor()));
        clearBtn.setVisible(false);
        clearBtn.setFocusable(false);
        clearBtn.setBorder(new EmptyBorder(4, 6, 4, 6));
        clearBtn.setContentAreaFilled(false);
        clearBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        clearBtn.setToolTipText("Clear search input");
        clearBtn.addActionListener(e -> {
            inputField.setText("");
            suggestionPopup.setVisible(false);
            inputField.requestFocusInWindow();
            if (onTextCleared != null) {
                onTextCleared.run();
            }
        });

        ThemeManager.stylePrimaryButton(searchBtn);
        searchBtn.setFont(new Font("Segoe UI", Font.BOLD, 13));
        searchBtn.setPreferredSize(new Dimension(92, Math.max(30, height - 10)));
        searchBtn.setVisible(showInlineSearchButton);
        searchBtn.setToolTipText("Run search (Enter)");
        searchBtn.addActionListener(e -> triggerSearch());

        JPanel rightGroup = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        rightGroup.setOpaque(false);
        rightGroup.add(clearBtn);
        if (showInlineSearchButton) {
            rightGroup.add(searchBtn);
        }

        add(iconLabel, BorderLayout.WEST);
        add(inputField, BorderLayout.CENTER);
        add(rightGroup, BorderLayout.EAST);

        wireEvents();
    }

    private void wireEvents() {
        inputField.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                focused = true;
                repaint();
                refreshSuggestions(true);
            }

            @Override
            public void focusLost(FocusEvent e) {
                focused = false;
                repaint();
            }
        });

        inputField.addActionListener(e -> {
            suggestionPopup.setVisible(false);
            triggerSearch();
        });

        inputField.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    suggestionPopup.setVisible(false);
                }
            }
        });

        inputField.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { onEdit(); }
            public void removeUpdate(DocumentEvent e) { onEdit(); }
            public void changedUpdate(DocumentEvent e) { onEdit(); }

            private void onEdit() {
                clearBtn.setVisible(!inputField.getText().isEmpty());
                refreshSuggestions(false);
            }
        });
    }

    public void setSuggestionProvider(Function<String, List<String>> provider) {
        this.suggestionProvider = provider;
    }

    public void setOnSearch(Consumer<String> onSearch) {
        this.onSearch = onSearch;
    }

    public void setOnSettledInput(Consumer<String> listener) { onSettledInput = listener; }

    public void setOnTextCleared(Runnable onTextCleared) {
        this.onTextCleared = onTextCleared;
    }

    public void triggerSearch() {
        suggestionPopup.setVisible(false);
        if (onSearch != null) {
            onSearch.accept(inputField.getText().trim());
        }
    }

    public String getText() {
        return inputField.getText();
    }

    public void setText(String text) {
        inputField.setText(text == null ? "" : text);
        clearBtn.setVisible(!inputField.getText().isEmpty());
    }

    public void focusInput() {
        inputField.requestFocusInWindow();
        inputField.selectAll();
    }

    public void setPlaceholder(String placeholder) {
        inputField.putClientProperty("JTextField.placeholderText", placeholder);
    }

    private void refreshSuggestions(boolean onFocusOnly) {
        if (suggestionProvider == null || !inputField.isFocusOwner()) {
            suggestionPopup.setVisible(false);
            return;
        }
        debounce.setRepeats(false);
        debounce.restart();
    }

    private void loadSuggestions() {
        String text=inputField.getText();
        if (onSettledInput != null && inputField.isFocusOwner()) onSettledInput.accept(text);
        if(suggestionsTask!=null) suggestionsTask.cancel(true);
        suggestionsTask=new SwingWorker<>() {
            protected List<String> doInBackground() { return suggestionProvider.apply(text); }
            protected void done() {
                if(isCancelled() || !inputField.isFocusOwner() || !text.equals(inputField.getText()) || !isShowing()) return;
                try { displaySuggestions(text,get()); } catch(Exception error) { suggestionPopup.setVisible(false); }
            }
        };
        suggestionsTask.execute();
    }

    private void displaySuggestions(String text,List<String> suggestions) {
        suggestionPopup.removeAll();
        if (suggestions == null || suggestions.isEmpty()) {
            suggestionPopup.setVisible(false);
            return;
        }
        for (String s : suggestions) {
            JMenuItem item = new JMenuItem(s, IconFactory.create(
                    text.trim().isEmpty() ? IconFactory.Kind.HISTORY : IconFactory.Kind.SEARCH,
                    14, ThemeManager.mutedTextColor()));
            item.setPreferredSize(new Dimension(Math.max(280, getWidth() - 24), 32));
            item.addActionListener(ev -> {
                applySuggestion(s);
                suggestionPopup.setVisible(false);
                triggerSearch();
            });
            suggestionPopup.add(item);
        }
        suggestionPopup.show(this, 12, getHeight() + 4);
        inputField.requestFocusInWindow();
    }

    private void applySuggestion(String suggestion) {
        String current = inputField.getText();
        if (current.trim().isEmpty() || suggestion.contains(" ")) {
            inputField.setText(suggestion);
            return;
        }
        int lastSpace = current.lastIndexOf(' ');
        if (lastSpace < 0) {
            inputField.setText(suggestion);
        } else {
            inputField.setText(current.substring(0, lastSpace + 1) + suggestion);
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int arc = getHeight();
        g2.setColor(ThemeManager.cardBackground());
        g2.fill(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, arc, arc));
        g2.setColor(focused ? ThemeManager.PRIMARY_ORANGE : ThemeManager.borderColor());
        g2.setStroke(new BasicStroke(focused ? 1.8f : 1.2f));
        g2.draw(new RoundRectangle2D.Double(0.8, 0.8, getWidth() - 1.8, getHeight() - 1.8, arc, arc));
        g2.dispose();
        super.paintComponent(g);
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (inputField != null) {
            inputField.setForeground(ThemeManager.primaryTextColor());
            inputField.setCaretColor(ThemeManager.PRIMARY_ORANGE);
            iconLabel.setIcon(IconFactory.create(IconFactory.Kind.SEARCH, 18, ThemeManager.mutedTextColor()));
            clearBtn.setIcon(IconFactory.create(IconFactory.Kind.CLEAR, 14, ThemeManager.mutedTextColor()));
            ThemeManager.stylePrimaryButton(searchBtn);
        }
    }
}
