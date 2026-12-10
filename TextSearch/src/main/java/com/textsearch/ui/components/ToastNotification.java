package com.textsearch.ui.components;

import com.textsearch.config.ThemeManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

/**
 * Non-blocking toast notification banner using the black/orange/white design system.
 */
public final class ToastNotification {
    public enum Level {
        SUCCESS, INFO, WARNING, ERROR
    }

    private ToastNotification() {
    }

    public static void show(JFrame frame, String message, Level level) {
        if (frame == null || message == null) {
            return;
        }
        Runnable task = () -> {
            JLayeredPane layered = frame.getLayeredPane();
            ToastPanel toast = new ToastPanel(message, level);
            toast.setSize(toast.getPreferredSize());

            int margin = 22;
            int x = Math.max(margin, frame.getContentPane().getWidth() - toast.getWidth() - margin);
            int y = Math.max(margin, frame.getContentPane().getHeight() - toast.getHeight() - 36);
            toast.setLocation(x, y);

            layered.add(toast, JLayeredPane.POPUP_LAYER);
            layered.revalidate();
            layered.repaint();

            Timer timer = new Timer(3200, e -> {
                layered.remove(toast);
                layered.revalidate();
                layered.repaint();
            });
            timer.setRepeats(false);
            timer.start();
        };
        if (SwingUtilities.isEventDispatchThread()) {
            task.run();
        } else {
            SwingUtilities.invokeLater(task);
        }
    }

    private static final class ToastPanel extends JPanel {
        private final Color accent;

        ToastPanel(String message, Level level) {
            setOpaque(false);
            setLayout(new BorderLayout(10, 0));
            setBorder(new EmptyBorder(10, 14, 10, 16));

            IconFactory.Kind kind = switch (level) {
                case SUCCESS -> IconFactory.Kind.CHECK;
                case WARNING -> IconFactory.Kind.WARNING;
                case ERROR -> IconFactory.Kind.ERROR;
                case INFO -> IconFactory.Kind.INFO;
            };
            this.accent = switch (level) {
                case SUCCESS -> ThemeManager.PRIMARY_ORANGE;
                case WARNING -> ThemeManager.PRIMARY_ORANGE;
                case ERROR -> ThemeManager.dangerColor();
                case INFO -> ThemeManager.PRIMARY_ORANGE;
            };

            JLabel icon = new JLabel(IconFactory.create(kind, 18, accent));
            JLabel text = new JLabel(message);
            text.setForeground(ThemeManager.WHITE);
            text.setFont(text.getFont().deriveFont(Font.BOLD, 13f));
            add(icon, BorderLayout.WEST);
            add(text, BorderLayout.CENTER);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(ThemeManager.PRIMARY_BLACK);
            g2.fill(new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, 12, 12));
            g2.setColor(accent);
            g2.setStroke(new BasicStroke(1.5f));
            g2.draw(new RoundRectangle2D.Double(1, 1, getWidth() - 2, getHeight() - 2, 12, 12));
            g2.dispose();
            super.paintComponent(g);
        }
    }
}
