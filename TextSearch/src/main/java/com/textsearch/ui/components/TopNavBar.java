package com.textsearch.ui.components;

import com.textsearch.config.ThemeManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Minimal black (#151515) top navigation bar with TextSearch logo on the left,
 * orange active indicator, responsive overflow menu, dark/light toggle, and busy indicator.
 */
public class TopNavBar extends JPanel {
    public record NavItem(String key, String label, IconFactory.Kind icon, String shortcutHint) {
    }

    private final List<NavItem> primaryItems;
    private final List<NavItem> secondaryItems;
    private final Map<String, NavButton> buttonMap = new LinkedHashMap<>();
    private final JPanel linksRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
    private final JButton overflowBtn = new JButton("More");
    private final JButton themeToggleBtn = new JButton();
    private final JProgressBar busyBar = new JProgressBar();
    private final JLabel statusChip = new JLabel();

    private final Consumer<String> onSelect;
    private String activeKey = "Home";

    public TopNavBar(List<NavItem> primaryItems,
                     List<NavItem> secondaryItems,
                     Consumer<String> onSelect,
                     Runnable onToggleTheme) {
        this.primaryItems = List.copyOf(primaryItems);
        this.secondaryItems = List.copyOf(secondaryItems);
        this.onSelect = onSelect;

        setLayout(new BorderLayout(12, 0));
        setBackground(ThemeManager.PRIMARY_BLACK);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, ThemeManager.SECONDARY_BLACK),
                new EmptyBorder(0, 18, 0, 16)
        ));
        setPreferredSize(new Dimension(0, 56));

        // Left: Brand Logo (clickable to Home)
        BrandWordmark logo = new BrandWordmark(19f, true);
        logo.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        logo.setToolTipText("TextSearch Home (Ctrl+1)");
        logo.setBorder(new EmptyBorder(12, 0, 12, 14));
        logo.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                onSelect.accept("Home");
            }
        });

        // Center: Nav Links + Overflow Button
        linksRow.setOpaque(false);
        for (NavItem item : primaryItems) {
            NavButton btn = new NavButton(item);
            btn.addActionListener(e -> onSelect.accept(item.key()));
            buttonMap.put(item.key(), btn);
            linksRow.add(btn);
        }

        overflowBtn.setIcon(IconFactory.create(IconFactory.Kind.MORE, 16, ThemeManager.WHITE));
        overflowBtn.setForeground(ThemeManager.WHITE);
        overflowBtn.setBackground(ThemeManager.SECONDARY_BLACK);
        overflowBtn.setFocusable(false);
        overflowBtn.setBorder(new EmptyBorder(8, 10, 8, 10));
        overflowBtn.setContentAreaFilled(false);
        overflowBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        overflowBtn.setToolTipText("More pages & tools");
        overflowBtn.addActionListener(e -> showOverflowMenu());

        JPanel centerContainer = new JPanel(new BorderLayout(4, 0));
        centerContainer.setOpaque(false);
        centerContainer.add(linksRow, BorderLayout.CENTER);
        centerContainer.add(overflowBtn, BorderLayout.EAST);

        // Right: Busy indicator + Theme Toggle
        JPanel rightBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 11));
        rightBox.setOpaque(false);

        statusChip.setForeground(ThemeManager.LIGHT_GREY);
        statusChip.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        statusChip.setVisible(false);

        busyBar.setIndeterminate(true);
        busyBar.setPreferredSize(new Dimension(90, 6));
        busyBar.setVisible(false);

        themeToggleBtn.setFocusable(false);
        themeToggleBtn.setContentAreaFilled(false);
        themeToggleBtn.setForeground(ThemeManager.WHITE);
        themeToggleBtn.setBorder(new EmptyBorder(6, 10, 6, 10));
        themeToggleBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        themeToggleBtn.setToolTipText("Toggle Light / Dark Theme");
        themeToggleBtn.addActionListener(e -> onToggleTheme.run());
        updateThemeButton();

        rightBox.add(statusChip);
        rightBox.add(busyBar);
        rightBox.add(themeToggleBtn);

        add(logo, BorderLayout.WEST);
        add(centerContainer, BorderLayout.CENTER);
        add(rightBox, BorderLayout.EAST);

        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                reflowOverflow();
            }
        });
        setActive("Home");
    }

    public void setActive(String key) {
        this.activeKey = key;
        for (var entry : buttonMap.entrySet()) {
            entry.getValue().setActive(entry.getKey().equals(key));
        }
        repaint();
    }

    public void updateThemeButton() {
        boolean dark = ThemeManager.isDarkMode();
        themeToggleBtn.setIcon(IconFactory.create(dark ? IconFactory.Kind.SUN : IconFactory.Kind.MOON, 16, ThemeManager.PRIMARY_ORANGE));
        themeToggleBtn.setText(dark ? "Light" : "Dark");
    }

    public void setBusy(boolean busy, String text) {
        busyBar.setVisible(busy);
        statusChip.setVisible(busy && text != null && !text.isBlank());
        statusChip.setText(text == null ? "" : text);
    }

    private void reflowOverflow() {
        int available = linksRow.getWidth();
        if (available <= 0) {
            return;
        }
        int used = 0;
        for (NavItem item : primaryItems) {
            NavButton btn = buttonMap.get(item.key());
            int prefW = btn.getPreferredSize().width + 6;
            boolean fits = (used + prefW) <= available;
            btn.setVisible(fits);
            if (fits) {
                used += prefW;
            }
        }
        linksRow.revalidate();
        linksRow.repaint();
    }

    private void showOverflowMenu() {
        JPopupMenu menu = new JPopupMenu();
        List<NavItem> overflowItems = new ArrayList<>();
        for (NavItem item : primaryItems) {
            NavButton btn = buttonMap.get(item.key());
            if (btn != null && !btn.isVisible()) {
                overflowItems.add(item);
            }
        }
        if (!overflowItems.isEmpty()) {
            for (NavItem item : overflowItems) {
                menu.add(createMenuItem(item));
            }
            menu.addSeparator();
        }
        for (NavItem item : secondaryItems) {
            menu.add(createMenuItem(item));
        }
        menu.show(overflowBtn, 0, overflowBtn.getHeight());
    }

    private JMenuItem createMenuItem(NavItem item) {
        boolean selected = item.key().equals(activeKey);
        Color iconColor = selected ? ThemeManager.PRIMARY_ORANGE : ThemeManager.primaryTextColor();
        JMenuItem mi = new JMenuItem(item.label(), IconFactory.create(item.icon(), 15, iconColor));
        if (selected) {
            mi.setForeground(ThemeManager.PRIMARY_ORANGE);
            mi.setFont(mi.getFont().deriveFont(Font.BOLD));
        }
        mi.setToolTipText(item.shortcutHint());
        mi.addActionListener(e -> onSelect.accept(item.key()));
        return mi;
    }

    @Override
    public void updateUI() {
        super.updateUI();
        setBackground(ThemeManager.PRIMARY_BLACK);
        if (themeToggleBtn != null) {
            updateThemeButton();
        }
    }

    private static final class NavButton extends JButton {
        private final NavItem item;
        private boolean active = false;

        NavButton(NavItem item) {
            super(item.label());
            this.item = item;
            setFocusable(false);
            setContentAreaFilled(false);
            setBorder(new EmptyBorder(16, 12, 16, 12));
            setIconTextGap(7);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText(item.label() + " (" + item.shortcutHint() + ")");
            setFont(new Font("Segoe UI", Font.PLAIN, 13.5f > 13 ? 13 : 13));
            setActive(false);
        }

        void setActive(boolean active) {
            this.active = active;
            Color c = active ? ThemeManager.PRIMARY_ORANGE : ThemeManager.WHITE;
            setForeground(c);
            setIcon(IconFactory.create(item.icon(), 15, c));
            setFont(new Font("Segoe UI", active ? Font.BOLD : Font.PLAIN, 13));
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (active) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setColor(ThemeManager.PRIMARY_ORANGE);
                g2.fillRect(10, getHeight() - 3, getWidth() - 20, 3);
                g2.dispose();
            }
        }
    }
}
