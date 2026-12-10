package com.textsearch.utils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.*;

/**
 * Centralized application logger writing structured logs to console and data/textsearch.log.
 */
public final class AppLogger {
    private static final Logger ROOT_LOGGER = Logger.getLogger("com.textsearch");
    private static volatile boolean initialized = false;

    private AppLogger() {
    }

    public static synchronized void init(Path logFile) {
        if (initialized) {
            return;
        }
        try {
            if (logFile.getParent() != null) {
                Files.createDirectories(logFile.getParent());
            }
            Logger global = Logger.getLogger("");
            for (Handler h : global.getHandlers()) {
                if (h instanceof ConsoleHandler) {
                    h.setLevel(Level.WARNING);
                }
            }
            ROOT_LOGGER.setUseParentHandlers(false);
            ROOT_LOGGER.setLevel(Level.INFO);

            FileHandler fileHandler = new FileHandler(logFile.toString(), 5 * 1024 * 1024, 3, true);
            fileHandler.setEncoding("UTF-8");
            fileHandler.setFormatter(new SimpleFormatter() {
                @Override
                public synchronized String format(LogRecord record) {
                    return String.format("%1$tF %1$tT [%2$-7s] %3$s - %4$s%5$s%n",
                            record.getMillis(),
                            record.getLevel().getName(),
                            record.getLoggerName(),
                            record.getMessage(),
                            record.getThrown() == null ? "" : " | " + record.getThrown());
                }
            });
            ROOT_LOGGER.addHandler(fileHandler);

            ConsoleHandler consoleHandler = new ConsoleHandler();
            consoleHandler.setLevel(Level.WARNING);
            ROOT_LOGGER.addHandler(consoleHandler);
            initialized = true;
        } catch (IOException e) {
            System.err.println("Failed to initialize file logger: " + e.getMessage());
        }
    }

    public static Logger get(Class<?> clazz) {
        if (!initialized) {
            init(Path.of("data", "textsearch.log"));
        }
        Logger logger = Logger.getLogger(clazz.getName());
        logger.setParent(ROOT_LOGGER);
        return logger;
    }

    public static void info(Class<?> clazz, String message) {
        get(clazz).info(message);
    }

    public static void warn(Class<?> clazz, String message) {
        get(clazz).warning(message);
    }

    public static void error(Class<?> clazz, String message, Throwable throwable) {
        get(clazz).log(Level.SEVERE, message, throwable);
    }
}
