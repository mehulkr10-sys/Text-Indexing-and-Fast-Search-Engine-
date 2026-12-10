package com.textsearch.ui.components;

import com.textsearch.config.ThemeManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Helpful empty-state panel shown when tables or search results have no items.
 */
public class EmptyStatePanel extends JPanel {
    private final JLabel iconLabel = new JLabel();
    private final JLabel titleLabel = new JLabel();
    private final JLabel descLabel = new JLabel();
    private final JButton actionButton = new JButton();
    private final IconFactory.Kind iconKind;

    public EmptyStatePanel(IconFactory.Kind iconKind, String title, String description,
                           String ctaLabel, Runnable onAction) {
        this.iconKind = iconKind;
        setOpaque(false);
        setLayout(new GridBagLayout());
        setBorder(new EmptyBorder(24, 24, 24, 24));

        JPanel stack = new JPanel();
        stack.setOpaque(false);
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));

        iconLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        iconLabel.setIcon(IconFactory.create(iconKind, 44, ThemeManager.mutedTextColor()));

        titleLabel.setText(title);
        titleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 16f));

        descLabel.setText("<html><div style='text-align:center; width:340px;'>" + description + "</div></html>");
        descLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        descLabel.setForeground(ThemeManager.mutedTextColor());

        stack.add(iconLabel);
        stack.add(Box.createVerticalStrut(12));
        stack.add(titleLabel);
        stack.add(Box.createVerticalStrut(6));
        stack.add(descLabel);

        if (ctaLabel != null && onAction != null) {
            actionButton.setText(ctaLabel);
            actionButton.setAlignmentX(Component.CENTER_ALIGNMENT);
            actionButton.addActionListener(e -> onAction.run());
            stack.add(Box.createVerticalStrut(14));
            stack.add(actionButton);
        }

        add(stack);
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (descLabel != null) {
            descLabel.setForeground(ThemeManager.mutedTextColor());
        }
        if (iconLabel != null && iconKind != null) {
            iconLabel.setIcon(IconFactory.create(iconKind, 44, ThemeManager.mutedTextColor()));
        }
    }
}
