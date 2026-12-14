package com.textsearch.config;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.*;
import java.awt.*;

/**
 * Manages the TextSearch Orange, Black, and White design system across Light and Dark FlatLaf themes.
 */
public final class ThemeManager {
    // Core Design System Palette
    public static final Color PRIMARY_ORANGE = new Color(0xFF, 0x78, 0x1F);      // #FF781F
    public static final Color ORANGE_HOVER = new Color(0xE9, 0x63, 0x10);        // #E96310
    public static final Color LIGHT_ORANGE = new Color(0xFF, 0xF0, 0xE5);        // #FFF0E5
    public static final Color DARK_ORANGE_TINT = new Color(0x2B, 0x1B, 0x12);    // subtle orange surface in dark mode

    public static final Color PRIMARY_BLACK = new Color(0x15, 0x15, 0x15);       // #151515
    public static final Color SECONDARY_BLACK = new Color(0x22, 0x22, 0x22);     // #222222
    public static final Color WHITE = new Color(0xFF, 0xFF, 0xFF);               // #FFFFFF
    public static final Color LIGHT_GREY = new Color(0xF4, 0xF4, 0xF4);          // #F4F4F4
    public static final Color BORDER_GREY = new Color(0xE0, 0xE0, 0xE0);         // #E0E0E0
    public static final Color SECONDARY_TEXT = new Color(0x77, 0x77, 0x77);      // #777777

    public static final Color DARK_BG = new Color(0x10, 0x11, 0x14);             // #101114
    public static final Color DARK_SURFACE = new Color(0x17, 0x19, 0x1E);        // #17191E
    public static final Color DARK_SUBTLE = new Color(0x1D, 0x20, 0x26);         // #1D2026
    public static final Color DARK_BORDER = new Color(0x28, 0x2C, 0x34);         // #282C34
    public static final Color DARK_TEXT = new Color(0xF1, 0xF3, 0xF5);           // #F1F3F5
    public static final Color DARK_MUTED = new Color(0x8E, 0x95, 0xA2);          // #8E95A2

    private static boolean darkMode = false;
    private static int baseFontSize = 14;

    private ThemeManager() {
    }

    public static void applyTheme(boolean dark, int fontSize) {
        darkMode = dark;
        baseFontSize = Math.max(11, Math.min(22, fontSize));

        UIManager.put("Component.arc", 10);
        UIManager.put("Button.arc", 10);
        UIManager.put("TextComponent.arc", 10);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.width", 9);
        UIManager.put("Component.focusWidth", 1);
        UIManager.put("Component.focusColor", PRIMARY_ORANGE);
        UIManager.put("Component.accentColor", PRIMARY_ORANGE);
        UIManager.put("TabbedPane.underlineColor", PRIMARY_ORANGE);
        UIManager.put("TabbedPane.focusColor", PRIMARY_ORANGE);
        UIManager.put("Table.showHorizontalLines", true);
        UIManager.put("Table.showVerticalLines", false);
        UIManager.put("Table.rowHeight", 34);
        UIManager.put("Table.selectionBackground", dark ? DARK_ORANGE_TINT : LIGHT_ORANGE);
        UIManager.put("Table.selectionForeground", dark ? WHITE : PRIMARY_BLACK);

        if (dark) {
            UIManager.put("Panel.background", DARK_BG);
            UIManager.put("Viewport.background", DARK_BG);
            UIManager.put("SplitPane.background", DARK_BG);
            UIManager.put("ScrollPane.background", DARK_BG);
            UIManager.put("TextField.background", DARK_SURFACE);
            UIManager.put("TextArea.background", DARK_SURFACE);
            UIManager.put("ComboBox.background", DARK_SURFACE);
            UIManager.put("List.background", DARK_SURFACE);
            UIManager.put("Table.background", DARK_SURFACE);
            UIManager.put("TableHeader.background", DARK_SUBTLE);
            UIManager.put("PopupMenu.background", DARK_SUBTLE);
            UIManager.put("MenuItem.background", DARK_SUBTLE);
            UIManager.put("Table.gridColor", DARK_BORDER);
            UIManager.put("Separator.foreground", DARK_BORDER);
            UIManager.put("Component.borderColor", DARK_BORDER);
            UIManager.put("ScrollBar.thumb", new Color(0x2F, 0x34, 0x3D));
            UIManager.put("ScrollBar.hoverThumbColor", new Color(0x42, 0x48, 0x54));
            FlatDarkLaf.setup();
        } else {
            for (String key : new String[]{"Viewport.background", "SplitPane.background", "ScrollPane.background",
                    "List.background", "PopupMenu.background", "MenuItem.background", "Table.gridColor",
                    "Separator.foreground", "ScrollBar.thumb", "ScrollBar.hoverThumbColor"}) {
                UIManager.put(key, null);
            }
            UIManager.put("Panel.background", WHITE);
            UIManager.put("TextField.background", WHITE);
            UIManager.put("TextArea.background", WHITE);
            UIManager.put("ComboBox.background", WHITE);
            UIManager.put("Table.background", WHITE);
            UIManager.put("TableHeader.background", LIGHT_GREY);
            UIManager.put("Component.borderColor", BORDER_GREY);
            FlatLightLaf.setup();
        }

        Font baseFont = new Font("Segoe UI", Font.PLAIN, baseFontSize);
        UIManager.put("defaultFont", baseFont);
        FlatLaf.updateUI();
        for (Window window : Window.getWindows()) {
            SwingUtilities.updateComponentTreeUI(window);
        }
    }

    public static void stylePrimaryButton(AbstractButton button) {
        button.setBackground(PRIMARY_ORANGE);
        button.setForeground(WHITE);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.putClientProperty("JButton.buttonType", "roundRect");
        button.putClientProperty("FlatLaf.style",
                "background: #FF781F; foreground: #FFFFFF; hoverBackground: #E96310; pressedBackground: #D4560B; borderWidth: 0");
    }

    public static void styleSecondaryButton(AbstractButton button) {
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        if (darkMode) {
            button.putClientProperty("FlatLaf.style",
                    "background: #1D2026; foreground: #F1F3F5; hoverBackground: #262A32; borderColor: #282C34");
        } else {
            button.putClientProperty("FlatLaf.style",
                    "background: #F4F4F4; foreground: #151515; hoverBackground: #EAEAEA; borderColor: #E0E0E0");
        }
    }

    public static boolean isDarkMode() {
        return darkMode;
    }

    public static int getBaseFontSize() {
        return baseFontSize;
    }

    public static Color accentColor() {
        return PRIMARY_ORANGE;
    }

    public static Color accentHoverColor() {
        return ORANGE_HOVER;
    }

    public static Color accentSoftBg() {
        return darkMode ? DARK_ORANGE_TINT : LIGHT_ORANGE;
    }

    public static Color primaryTextColor() {
        return darkMode ? DARK_TEXT : PRIMARY_BLACK;
    }

    public static Color cardBackground() {
        return darkMode ? DARK_SURFACE : WHITE;
    }

    public static Color surfaceBackground() {
        return darkMode ? DARK_BG : WHITE;
    }

    public static Color subtleSurfaceBackground() {
        return darkMode ? DARK_SUBTLE : LIGHT_GREY;
    }

    public static Color navBackground() {
        return PRIMARY_BLACK;
    }

    public static Color navSecondaryBackground() {
        return SECONDARY_BLACK;
    }

    public static Color borderColor() {
        return darkMode ? DARK_BORDER : BORDER_GREY;
    }

    public static Color mutedTextColor() {
        return darkMode ? DARK_MUTED : SECONDARY_TEXT;
    }

    public static Color successColor() {
        return darkMode ? new Color(0x34, 0xD3, 0x99) : new Color(0x16, 0xA3, 0x4A);
    }

    public static Color warningColor() {
        return PRIMARY_ORANGE;
    }

    public static Color dangerColor() {
        return darkMode ? new Color(0xF8, 0x71, 0x71) : new Color(0xDC, 0x26, 0x26);
    }

    public static Color highlightColor() {
        return darkMode ? new Color(0x7C, 0x39, 0x0E) : LIGHT_ORANGE;
    }
}
