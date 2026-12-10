package com.textsearch.ui.components;

import com.textsearch.config.ThemeManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Compact KPI metric card using the Orange, Black, and White design palette.
 */
public class StatCard extends RoundedPanel {
    private final JLabel titleLabel = new JLabel();
    private final JLabel valueLabel = new JLabel();
    private final JLabel subtitleLabel = new JLabel();
    private final JLabel iconLabel = new JLabel();
    private final IconFactory.Kind iconKind;
    private final Color accentColor;

    public StatCard(String title, String initialValue, String subtitle, IconFactory.Kind iconKind, Color accentColor) {
        super(12, true);
        this.iconKind = iconKind;
        this.accentColor = accentColor;
        setLayout(new BorderLayout(8, 4));
        setBorder(new EmptyBorder(12, 14, 12, 14));

        JPanel topRow = new JPanel(new BorderLayout(8, 0));
        topRow.setOpaque(false);
        titleLabel.setText(title);
        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 11.5f));
        titleLabel.setForeground(ThemeManager.mutedTextColor());

        iconLabel.setIcon(IconFactory.create(iconKind, 17, accentColor));
        topRow.add(titleLabel, BorderLayout.CENTER);
        topRow.add(iconLabel, BorderLayout.EAST);

        valueLabel.setText(initialValue);
        valueLabel.setFont(valueLabel.getFont().deriveFont(Font.BOLD, 22f));
        valueLabel.setForeground(ThemeManager.primaryTextColor());

        subtitleLabel.setText(subtitle);
        subtitleLabel.setFont(subtitleLabel.getFont().deriveFont(Font.PLAIN, 11.5f));
        subtitleLabel.setForeground(ThemeManager.mutedTextColor());

        add(topRow, BorderLayout.NORTH);
        add(valueLabel, BorderLayout.CENTER);
        add(subtitleLabel, BorderLayout.SOUTH);
    }

    public void setStat(String value, String subtitle) {
        valueLabel.setText(value);
        if (subtitle != null) {
            subtitleLabel.setText(subtitle);
        }
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (titleLabel != null) {
            titleLabel.setForeground(ThemeManager.mutedTextColor());
            valueLabel.setForeground(ThemeManager.primaryTextColor());
            subtitleLabel.setForeground(ThemeManager.mutedTextColor());
        }
        if (iconLabel != null && iconKind != null) {
            iconLabel.setIcon(IconFactory.create(iconKind, 17, accentColor));
        }
    }
}
