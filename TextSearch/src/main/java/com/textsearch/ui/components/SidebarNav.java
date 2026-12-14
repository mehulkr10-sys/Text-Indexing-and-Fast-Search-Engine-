package com.textsearch.ui.components;

import com.textsearch.config.ThemeManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Collapsible vertical sidebar navigation with icon-only rail mode and labeled expanded mode.
 */
public class SidebarNav extends JPanel {
    public record NavItem(String key, String label, IconFactory.Kind icon, String shortcutHint) {
    }

    private final Map<String, JToggleButton> buttons = new LinkedHashMap<>();
    private final Map<String, NavItem> itemMap = new LinkedHashMap<>();
    private final ButtonGroup group = new ButtonGroup();
    private final JPanel itemsPanel = new JPanel();
    private final JLabel brandLabel = new JLabel(com.textsearch.config.AppConfig.APP_NAME);
    private final JLabel subtitleLabel = new JLabel("Search Engine");
    private final JButton collapseBtn = new JButton();

    private boolean collapsed = false;
    private String activeKey;

    public SidebarNav(NavItem[] items, Consumer<String> onSelect) {
        setLayout(new BorderLayout());
        setBackground(ThemeManager.subtleSurfaceBackground());
        setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, ThemeManager.borderColor()));
        setPreferredSize(new Dimension(224, 0));

        JPanel header = new JPanel(new BorderLayout(8, 0));
        header.setOpaque(false);
        header.setBorder(new EmptyBorder(16, 14, 16, 12));

        JPanel brandBox = new JPanel();
        brandBox.setOpaque(false);
        brandBox.setLayout(new BoxLayout(brandBox, BoxLayout.Y_AXIS));
        brandLabel.setFont(brandLabel.getFont().deriveFont(Font.BOLD, 18f));
        subtitleLabel.setFont(subtitleLabel.getFont().deriveFont(Font.PLAIN, 11f));
        subtitleLabel.setForeground(ThemeManager.mutedTextColor());
        brandBox.add(brandLabel);
        brandBox.add(subtitleLabel);

        collapseBtn.setIcon(IconFactory.createThemeAware(IconFactory.Kind.MENU, 18));
        collapseBtn.setToolTipText("Collapse / Expand Sidebar (Ctrl+B)");
        collapseBtn.setFocusable(false);
        collapseBtn.putClientProperty("JButton.buttonType", "toolBarButton");
        collapseBtn.addActionListener(e -> toggleCollapsed());

        header.add(brandBox, BorderLayout.CENTER);
        header.add(collapseBtn, BorderLayout.EAST);

        itemsPanel.setOpaque(false);
        itemsPanel.setLayout(new BoxLayout(itemsPanel, BoxLayout.Y_AXIS));
        itemsPanel.setBorder(new EmptyBorder(4, 10, 12, 10));

        for (NavItem item : items) {
            itemMap.put(item.key(), item);
            JToggleButton btn = new JToggleButton(item.label());
            btn.setIcon(IconFactory.createThemeAware(item.icon(), 18));
            btn.setHorizontalAlignment(SwingConstants.LEFT);
            btn.setIconTextGap(12);
            btn.setFocusable(false);
            btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
            btn.setPreferredSize(new Dimension(200, 40));
            btn.setBorder(new EmptyBorder(8, 12, 8, 12));
            btn.setToolTipText(item.label() + " (" + item.shortcutHint() + ")");
            btn.putClientProperty("JButton.buttonType", "borderless");
            btn.addActionListener(e -> {
                setActive(item.key());
                onSelect.accept(item.key());
            });
            group.add(btn);
            buttons.put(item.key(), btn);
            itemsPanel.add(btn);
            itemsPanel.add(Box.createVerticalStrut(4));
        }

        add(header, BorderLayout.NORTH);
        add(itemsPanel, BorderLayout.CENTER);

        if (items.length > 0) {
            setActive(items[0].key());
        }
    }

    public void setActive(String key) {
        this.activeKey = key;
        for (var entry : buttons.entrySet()) {
            boolean selected = entry.getKey().equals(key);
            JToggleButton b = entry.getValue();
            b.setSelected(selected);
            if (selected) {
                b.setBackground(ThemeManager.accentSoftBg());
                b.setOpaque(true);
            } else {
                b.setOpaque(false);
            }
        }
        repaint();
    }

    public void toggleCollapsed() {
        collapsed = !collapsed;
        setPreferredSize(new Dimension(collapsed ? 66 : 224, 0));
        brandLabel.setVisible(!collapsed);
        subtitleLabel.setVisible(!collapsed);
        for (var entry : buttons.entrySet()) {
            JToggleButton btn = entry.getValue();
            NavItem item = itemMap.get(entry.getKey());
            if (collapsed) {
                btn.setText("");
                btn.setHorizontalAlignment(SwingConstants.CENTER);
                btn.setBorder(new EmptyBorder(8, 8, 8, 8));
            } else {
                btn.setText(item.label());
                btn.setHorizontalAlignment(SwingConstants.LEFT);
                btn.setBorder(new EmptyBorder(8, 12, 8, 12));
            }
        }
        revalidate();
        repaint();
    }

    @Override
    public void updateUI() {
        super.updateUI();
        setBackground(ThemeManager.subtleSurfaceBackground());
        setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, ThemeManager.borderColor()));
        if (subtitleLabel != null) {
            subtitleLabel.setForeground(ThemeManager.mutedTextColor());
        }
        if (collapseBtn != null) {
            collapseBtn.setIcon(IconFactory.createThemeAware(IconFactory.Kind.MENU, 18));
        }
        if (buttons != null && itemMap != null) {
            for (var entry : buttons.entrySet()) {
                NavItem item = itemMap.get(entry.getKey());
                if (item != null) {
                    entry.getValue().setIcon(IconFactory.createThemeAware(item.icon(), 18));
                }
            }
            if (activeKey != null) {
                setActive(activeKey);
            }
        }
    }
}
