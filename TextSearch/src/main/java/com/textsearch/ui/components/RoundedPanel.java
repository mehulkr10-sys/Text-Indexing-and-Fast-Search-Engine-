package com.textsearch.ui.components;

import com.textsearch.config.ThemeManager;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

/**
 * Clean flat container panel with rounded corners and theme-aware 1px border.
 */
public class RoundedPanel extends JPanel {
    private final int cornerRadius;
    private final boolean useCardBackground;

    public RoundedPanel() {
        this(12, true);
    }

    public RoundedPanel(int cornerRadius, boolean useCardBackground) {
        this.cornerRadius = cornerRadius;
        this.useCardBackground = useCardBackground;
        setOpaque(false);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Color bg = useCardBackground ? ThemeManager.cardBackground() : ThemeManager.subtleSurfaceBackground();
        g2.setColor(bg);
        g2.fill(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, cornerRadius, cornerRadius));
        g2.setColor(ThemeManager.borderColor());
        g2.draw(new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1.5, getHeight() - 1.5, cornerRadius, cornerRadius));
        g2.dispose();
        super.paintComponent(g);
    }
}
