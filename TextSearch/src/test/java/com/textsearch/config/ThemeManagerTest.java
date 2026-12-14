package com.textsearch.config;

import javax.swing.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ThemeManagerTest {
    @Test void existingSurfacesFollowRepeatedThemeSwitches() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            ThemeManager.applyTheme(false, 14);
            var panel = new JPanel();
            var area = new JTextArea();
            var list = new JList<>();
            panel.add(new JScrollPane(area));
            panel.add(list);
            try {
                for (boolean dark : new boolean[]{true, false, true, false}) {
                    ThemeManager.applyTheme(dark, 14);
                    SwingUtilities.updateComponentTreeUI(panel);
                    assertEquals(dark ? ThemeManager.DARK_BG : ThemeManager.WHITE, panel.getBackground());
                    assertEquals(dark ? ThemeManager.DARK_SURFACE : ThemeManager.WHITE, area.getBackground());
                    assertEquals(dark ? ThemeManager.DARK_SURFACE : ThemeManager.WHITE, list.getBackground());
                }
            } finally {
                ThemeManager.applyTheme(false, 14);
            }
        });
    }
}
