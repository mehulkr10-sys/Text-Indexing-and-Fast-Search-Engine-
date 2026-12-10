package com.textsearch.utils;

import java.text.DecimalFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Formatting helpers for file sizes, execution durations, numbers, and timestamps.
 */
public final class FormatUtils {
    private static final DecimalFormat NUM_FMT = new DecimalFormat("#,##0");
    private static final DateTimeFormatter TS_DISPLAY = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private FormatUtils() {
    }

    public static String formatBytes(long bytes) {
        if (bytes < 0) {
            return "0 B";
        }
        if (bytes < 1024) {
            return bytes + " B";
        }
        double kb = bytes / 1024.0;
        if (kb < 1024) {
            return String.format("%.1f KB", kb);
        }
        double mb = kb / 1024.0;
        if (mb < 1024) {
            return String.format("%.2f MB", mb);
        }
        double gb = mb / 1024.0;
        return String.format("%.2f GB", gb);
    }

    public static String formatDurationMs(double ms) {
        if (ms < 1.0) {
            return String.format("%.3f ms", ms);
        }
        if (ms < 1000.0) {
            return String.format("%.2f ms", ms);
        }
        return String.format("%.2f s", ms / 1000.0);
    }

    public static String formatNumber(long value) {
        return NUM_FMT.format(value);
    }

    public static String nowTimestamp() {
        return LocalDateTime.now().format(TS_DISPLAY);
    }
}
