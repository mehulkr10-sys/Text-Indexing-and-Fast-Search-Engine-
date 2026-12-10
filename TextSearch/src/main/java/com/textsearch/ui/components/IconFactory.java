package com.textsearch.ui.components;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;

/**
 * Generates crisp vector Graphics2D icons without relying on platform-dependent emojis.
 */
public final class IconFactory {
    public enum Kind {
        HOME,
        DASHBOARD,
        SEARCH,
        LIBRARY,
        INDEX,
        HISTORY,
        ANALYTICS,
        SETTINGS,
        ABOUT,
        MENU,
        MORE,
        CLEAR,
        SLIDERS,
        UPLOAD,
        FOLDER,
        REFRESH,
        TRASH,
        EXPORT,
        CHECK,
        WARNING,
        ERROR,
        INFO,
        SUN,
        MOON,
        OPEN_FILE,
        DATABASE
    }

    private IconFactory() {
    }

    public static Icon create(Kind kind, int size, Color color) {
        return new VectorIcon(kind, size, color);
    }

    public static Icon createThemeAware(Kind kind, int size) {
        return new VectorIcon(kind, size, null);
    }

    private static final class VectorIcon implements Icon {
        private final Kind kind;
        private final int size;
        private final Color fixedColor;

        VectorIcon(Kind kind, int size, Color fixedColor) {
            this.kind = kind;
            this.size = size;
            this.fixedColor = fixedColor;
        }

        @Override
        public int getIconWidth() {
            return size;
        }

        @Override
        public int getIconHeight() {
            return size;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            Color fg = fixedColor != null ? fixedColor
                    : (c != null && c.getForeground() != null ? c.getForeground() : UIManager.getColor("Label.foreground"));
            if (fg == null) {
                fg = Color.GRAY;
            }
            g2.setColor(fg);
            float stroke = Math.max(1.5f, size / 11f);
            g2.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

            double s = size;
            g2.translate(x, y);

            switch (kind) {
                case HOME -> {
                    Path2D roof = new Path2D.Double();
                    roof.moveTo(s * 0.14, s * 0.48);
                    roof.lineTo(s * 0.50, s * 0.16);
                    roof.lineTo(s * 0.86, s * 0.48);
                    g2.draw(roof);
                    Path2D body = new Path2D.Double();
                    body.moveTo(s * 0.24, s * 0.44);
                    body.lineTo(s * 0.24, s * 0.84);
                    body.lineTo(s * 0.76, s * 0.84);
                    body.lineTo(s * 0.76, s * 0.44);
                    g2.draw(body);
                    g2.draw(new RoundRectangle2D.Double(s * 0.42, s * 0.58, s * 0.16, s * 0.26, 2, 2));
                }
                case DASHBOARD -> {
                    double gap = s * 0.12;
                    double box = (s - gap * 3) / 2.0;
                    g2.draw(new RoundRectangle2D.Double(gap, gap, box, box, 3, 3));
                    g2.draw(new RoundRectangle2D.Double(gap * 2 + box, gap, box, box * 0.7, 3, 3));
                    g2.draw(new RoundRectangle2D.Double(gap, gap * 2 + box, box, box * 0.7, 3, 3));
                    g2.draw(new RoundRectangle2D.Double(gap * 2 + box, gap * 1.7 + box * 0.7, box, box * 1.0, 3, 3));
                }
                case SEARCH -> {
                    double r = s * 0.54;
                    g2.draw(new Ellipse2D.Double(s * 0.14, s * 0.14, r, r));
                    g2.draw(new Line2D.Double(s * 0.61, s * 0.61, s * 0.86, s * 0.86));
                }
                case LIBRARY -> {
                    g2.draw(new RoundRectangle2D.Double(s * 0.16, s * 0.16, s * 0.68, s * 0.68, 4, 4));
                    g2.draw(new Line2D.Double(s * 0.30, s * 0.36, s * 0.70, s * 0.36));
                    g2.draw(new Line2D.Double(s * 0.30, s * 0.52, s * 0.70, s * 0.52));
                    g2.draw(new Line2D.Double(s * 0.30, s * 0.68, s * 0.54, s * 0.68));
                }
                case INDEX -> {
                    g2.draw(new Ellipse2D.Double(s * 0.38, s * 0.12, s * 0.24, s * 0.24));
                    g2.draw(new Ellipse2D.Double(s * 0.12, s * 0.64, s * 0.24, s * 0.24));
                    g2.draw(new Ellipse2D.Double(s * 0.64, s * 0.64, s * 0.24, s * 0.24));
                    g2.draw(new Line2D.Double(s * 0.44, s * 0.34, s * 0.28, s * 0.64));
                    g2.draw(new Line2D.Double(s * 0.56, s * 0.34, s * 0.72, s * 0.64));
                }
                case HISTORY -> {
                    g2.draw(new Arc2D.Double(s * 0.16, s * 0.16, s * 0.68, s * 0.68, 45, 290, Arc2D.OPEN));
                    g2.draw(new Line2D.Double(s * 0.50, s * 0.30, s * 0.50, s * 0.52));
                    g2.draw(new Line2D.Double(s * 0.50, s * 0.52, s * 0.66, s * 0.60));
                }
                case ANALYTICS -> {
                    g2.draw(new Line2D.Double(s * 0.14, s * 0.84, s * 0.86, s * 0.84));
                    g2.draw(new Line2D.Double(s * 0.26, s * 0.84, s * 0.26, s * 0.52));
                    g2.draw(new Line2D.Double(s * 0.50, s * 0.84, s * 0.50, s * 0.26));
                    g2.draw(new Line2D.Double(s * 0.74, s * 0.84, s * 0.74, s * 0.40));
                }
                case SETTINGS -> {
                    g2.draw(new Ellipse2D.Double(s * 0.34, s * 0.34, s * 0.32, s * 0.32));
                    for (int i = 0; i < 8; i++) {
                        double ang = i * Math.PI / 4.0;
                        g2.draw(new Line2D.Double(
                                s * 0.5 + Math.cos(ang) * s * 0.26,
                                s * 0.5 + Math.sin(ang) * s * 0.26,
                                s * 0.5 + Math.cos(ang) * s * 0.38,
                                s * 0.5 + Math.sin(ang) * s * 0.38
                        ));
                    }
                }
                case ABOUT, INFO -> {
                    g2.draw(new Ellipse2D.Double(s * 0.14, s * 0.14, s * 0.72, s * 0.72));
                    g2.draw(new Line2D.Double(s * 0.50, s * 0.44, s * 0.50, s * 0.70));
                    g2.fill(new Ellipse2D.Double(s * 0.46, s * 0.28, s * 0.08, s * 0.08));
                }
                case MENU -> {
                    g2.draw(new Line2D.Double(s * 0.18, s * 0.28, s * 0.82, s * 0.28));
                    g2.draw(new Line2D.Double(s * 0.18, s * 0.50, s * 0.82, s * 0.50));
                    g2.draw(new Line2D.Double(s * 0.18, s * 0.72, s * 0.82, s * 0.72));
                }
                case MORE -> {
                    double r = s * 0.12;
                    g2.fill(new Ellipse2D.Double(s * 0.44, s * 0.18, r, r));
                    g2.fill(new Ellipse2D.Double(s * 0.44, s * 0.44, r, r));
                    g2.fill(new Ellipse2D.Double(s * 0.44, s * 0.70, r, r));
                }
                case CLEAR -> {
                    g2.draw(new Line2D.Double(s * 0.26, s * 0.26, s * 0.74, s * 0.74));
                    g2.draw(new Line2D.Double(s * 0.74, s * 0.26, s * 0.26, s * 0.74));
                }
                case SLIDERS -> {
                    g2.draw(new Line2D.Double(s * 0.16, s * 0.30, s * 0.84, s * 0.30));
                    g2.draw(new Line2D.Double(s * 0.16, s * 0.50, s * 0.84, s * 0.50));
                    g2.draw(new Line2D.Double(s * 0.16, s * 0.70, s * 0.84, s * 0.70));
                    g2.fill(new Ellipse2D.Double(s * 0.30, s * 0.23, s * 0.14, s * 0.14));
                    g2.fill(new Ellipse2D.Double(s * 0.58, s * 0.43, s * 0.14, s * 0.14));
                    g2.fill(new Ellipse2D.Double(s * 0.38, s * 0.63, s * 0.14, s * 0.14));
                }
                case UPLOAD -> {
                    g2.draw(new Line2D.Double(s * 0.50, s * 0.66, s * 0.50, s * 0.20));
                    g2.draw(new Line2D.Double(s * 0.50, s * 0.20, s * 0.32, s * 0.38));
                    g2.draw(new Line2D.Double(s * 0.50, s * 0.20, s * 0.68, s * 0.38));
                    g2.draw(new Line2D.Double(s * 0.18, s * 0.76, s * 0.82, s * 0.76));
                }
                case FOLDER -> {
                    Path2D p = new Path2D.Double();
                    p.moveTo(s * 0.14, s * 0.28);
                    p.lineTo(s * 0.40, s * 0.28);
                    p.lineTo(s * 0.48, s * 0.38);
                    p.lineTo(s * 0.86, s * 0.38);
                    p.lineTo(s * 0.86, s * 0.78);
                    p.lineTo(s * 0.14, s * 0.78);
                    p.closePath();
                    g2.draw(p);
                }
                case REFRESH -> {
                    g2.draw(new Arc2D.Double(s * 0.18, s * 0.18, s * 0.64, s * 0.64, 30, 290, Arc2D.OPEN));
                    g2.draw(new Line2D.Double(s * 0.72, s * 0.22, s * 0.82, s * 0.34));
                    g2.draw(new Line2D.Double(s * 0.72, s * 0.22, s * 0.60, s * 0.30));
                }
                case TRASH -> {
                    g2.draw(new Line2D.Double(s * 0.20, s * 0.28, s * 0.80, s * 0.28));
                    g2.draw(new Line2D.Double(s * 0.38, s * 0.20, s * 0.62, s * 0.20));
                    g2.draw(new RoundRectangle2D.Double(s * 0.26, s * 0.28, s * 0.48, s * 0.54, 3, 3));
                    g2.draw(new Line2D.Double(s * 0.42, s * 0.40, s * 0.42, s * 0.70));
                    g2.draw(new Line2D.Double(s * 0.58, s * 0.40, s * 0.58, s * 0.70));
                }
                case EXPORT -> {
                    g2.draw(new RoundRectangle2D.Double(s * 0.18, s * 0.24, s * 0.52, s * 0.58, 4, 4));
                    g2.draw(new Line2D.Double(s * 0.48, s * 0.50, s * 0.84, s * 0.18));
                    g2.draw(new Line2D.Double(s * 0.64, s * 0.18, s * 0.84, s * 0.18));
                    g2.draw(new Line2D.Double(s * 0.84, s * 0.18, s * 0.84, s * 0.38));
                }
                case CHECK -> {
                    g2.draw(new Line2D.Double(s * 0.20, s * 0.52, s * 0.42, s * 0.74));
                    g2.draw(new Line2D.Double(s * 0.42, s * 0.74, s * 0.82, s * 0.28));
                }
                case WARNING -> {
                    Path2D tri = new Path2D.Double();
                    tri.moveTo(s * 0.50, s * 0.16);
                    tri.lineTo(s * 0.86, s * 0.82);
                    tri.lineTo(s * 0.14, s * 0.82);
                    tri.closePath();
                    g2.draw(tri);
                    g2.draw(new Line2D.Double(s * 0.50, s * 0.40, s * 0.50, s * 0.58));
                    g2.fill(new Ellipse2D.Double(s * 0.46, s * 0.67, s * 0.08, s * 0.08));
                }
                case ERROR -> {
                    g2.draw(new Ellipse2D.Double(s * 0.14, s * 0.14, s * 0.72, s * 0.72));
                    g2.draw(new Line2D.Double(s * 0.36, s * 0.36, s * 0.64, s * 0.64));
                    g2.draw(new Line2D.Double(s * 0.64, s * 0.36, s * 0.36, s * 0.64));
                }
                case SUN -> {
                    g2.draw(new Ellipse2D.Double(s * 0.34, s * 0.34, s * 0.32, s * 0.32));
                    for (int i = 0; i < 8; i++) {
                        double ang = i * Math.PI / 4.0;
                        g2.draw(new Line2D.Double(
                                s * 0.5 + Math.cos(ang) * s * 0.26,
                                s * 0.5 + Math.sin(ang) * s * 0.26,
                                s * 0.5 + Math.cos(ang) * s * 0.38,
                                s * 0.5 + Math.sin(ang) * s * 0.38
                        ));
                    }
                }
                case MOON -> g2.draw(new Arc2D.Double(s * 0.20, s * 0.18, s * 0.62, s * 0.64, 45, 240, Arc2D.OPEN));
                case OPEN_FILE -> {
                    g2.draw(new RoundRectangle2D.Double(s * 0.18, s * 0.14, s * 0.56, s * 0.72, 4, 4));
                    g2.draw(new Line2D.Double(s * 0.32, s * 0.38, s * 0.60, s * 0.38));
                    g2.draw(new Line2D.Double(s * 0.32, s * 0.54, s * 0.60, s * 0.54));
                }
                case DATABASE -> {
                    g2.draw(new Ellipse2D.Double(s * 0.20, s * 0.14, s * 0.60, s * 0.22));
                    g2.draw(new Line2D.Double(s * 0.20, s * 0.25, s * 0.20, s * 0.74));
                    g2.draw(new Line2D.Double(s * 0.80, s * 0.25, s * 0.80, s * 0.74));
                    g2.draw(new Arc2D.Double(s * 0.20, s * 0.62, s * 0.60, s * 0.22, 180, 180, Arc2D.OPEN));
                }
            }
            g2.dispose();
        }
    }
}
