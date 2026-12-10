package com.textsearch;

import com.textsearch.config.AppConfig;
import com.textsearch.config.ThemeManager;
import com.textsearch.controllers.AppController;
import com.textsearch.ui.MainFrame;
import com.textsearch.utils.AppLogger;

import javax.swing.*;

/**
 * Application entry point bootstrapping logging, persistence, theme, and Swing UI.
 */
public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        AppLogger.init(AppConfig.LOG_FILE_PATH);
        try {
            AppController controller = new AppController();
            ThemeManager.applyTheme(controller.getSettings().darkTheme(), controller.getSettings().fontSize());

            SwingUtilities.invokeLater(() -> {
                MainFrame frame = new MainFrame(controller);
                frame.setVisible(true);
            });
        } catch (Exception ex) {
            AppLogger.error(Main.class, "Fatal startup error", ex);
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(
                    null,
                    "Failed to start TextSearch:\n" + ex.getMessage(),
                    "Startup Error",
                    JOptionPane.ERROR_MESSAGE
            ));
        }
    }
}
