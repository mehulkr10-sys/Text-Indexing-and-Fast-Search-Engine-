package com.textsearch;

import com.textsearch.config.AppConfig;
import com.textsearch.config.ThemeManager;
import com.textsearch.controllers.BackendAppController;
import com.textsearch.ui.FrontendMainWindow;
import com.textsearch.utils.AppLogger;

import javax.swing.*;

/**
 * Application entry point bootstrapping logging, persistence, theme, and Swing UI.
 */
public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        boolean smokeTest = args.length == 1 && "--smoke-test".equals(args[0]);
        AppLogger.init(AppConfig.LOG_FILE_PATH);
        try {
            BackendAppController controller = new BackendAppController();
            ThemeManager.applyTheme(controller.getSettings().darkTheme(), controller.getSettings().fontSize());

            SwingUtilities.invokeLater(() -> {
                try {
                    FrontendMainWindow frame = new FrontendMainWindow(controller);
                    if (smokeTest) {
                        for (String page : java.util.List.of("Search", "AI", "Study", "Graph", "Web", "Settings")) frame.navigateTo(page);
                        frame.dispose();
                        controller.close();
                        java.nio.file.Files.writeString(java.nio.file.Path.of("indexora-smoke.ok"), frame.getTitle());
                        System.exit(0);
                    }
                    frame.setVisible(true);
                } catch (Exception | LinkageError failure) {
                    AppLogger.error(Main.class, "Unable to initialize the desktop interface", failure);
                    if (smokeTest) System.exit(1);
                    JOptionPane.showMessageDialog(null, failure.toString(), "Startup Error", JOptionPane.ERROR_MESSAGE);
                }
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
