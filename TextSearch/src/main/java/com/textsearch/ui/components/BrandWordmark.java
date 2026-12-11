package com.textsearch.ui.components;

import com.textsearch.config.ThemeManager;

import javax.swing.*;
import java.awt.*;

/**
 * Two-tone TextSearch wordmark ("Text" in black/white + "Search" in primary orange #FF781F).
 */
public class BrandWordmark extends JPanel {
    private final JLabel textPart = new JLabel("Indexora ");
    private final JLabel searchPart = new JLabel("AI");
    private final boolean forceWhiteLeft;

    public BrandWordmark(float fontSize, boolean forceWhiteLeft) {
        this.forceWhiteLeft = forceWhiteLeft;
        setOpaque(false);
        setLayout(new FlowLayout(FlowLayout.CENTER, 0, 0));

        Font font = new Font("Segoe UI", Font.BOLD, Math.round(fontSize));
        textPart.setFont(font);
        searchPart.setFont(font);
        searchPart.setForeground(ThemeManager.PRIMARY_ORANGE);
        updateLeftColor();

        add(textPart);
        add(searchPart);
    }

    private void updateLeftColor() {
        if (forceWhiteLeft) {
            textPart.setForeground(ThemeManager.WHITE);
        } else {
            textPart.setForeground(ThemeManager.isDarkMode() ? ThemeManager.WHITE : ThemeManager.PRIMARY_BLACK);
        }
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (textPart != null) {
            updateLeftColor();
            searchPart.setForeground(ThemeManager.PRIMARY_ORANGE);
        }
    }
}
