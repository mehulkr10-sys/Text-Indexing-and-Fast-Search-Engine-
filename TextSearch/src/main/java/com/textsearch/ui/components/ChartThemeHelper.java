package com.textsearch.ui.components;

import com.textsearch.config.ThemeManager;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PiePlot;
import org.jfree.chart.plot.Plot;
import org.jfree.chart.renderer.category.BarRenderer;
import org.jfree.chart.renderer.category.StandardBarPainter;

import java.awt.*;

/**
 * Applies the Orange, Black, and White theme to JFreeChart charts.
 */
public final class ChartThemeHelper {
    private static final Color[] SERIES_PALETTE = {
            ThemeManager.PRIMARY_ORANGE,
            new Color(0x22, 0x22, 0x22),
            new Color(0xFF, 0xA4, 0x63),
            new Color(0x77, 0x77, 0x77),
            new Color(0xE9, 0x63, 0x10)
    };

    private ChartThemeHelper() {
    }

    public static void applyTheme(JFreeChart chart) {
        Color cardBg = ThemeManager.cardBackground();
        Color fg = ThemeManager.primaryTextColor();
        Color grid = ThemeManager.borderColor();

        chart.setBackgroundPaint(cardBg);
        if (chart.getTitle() != null) {
            chart.getTitle().setPaint(fg);
            chart.getTitle().setFont(new Font("Segoe UI", Font.BOLD, 14));
        }
        if (chart.getLegend() != null) {
            chart.getLegend().setBackgroundPaint(cardBg);
            chart.getLegend().setItemPaint(fg);
        }

        Plot plot = chart.getPlot();
        plot.setBackgroundPaint(cardBg);
        plot.setOutlinePaint(null);

        if (plot instanceof CategoryPlot cp) {
            cp.setRangeGridlinePaint(grid);
            cp.setDomainGridlinePaint(grid);
            cp.getDomainAxis().setTickLabelPaint(fg);
            cp.getDomainAxis().setLabelPaint(fg);
            cp.getRangeAxis().setTickLabelPaint(fg);
            cp.getRangeAxis().setLabelPaint(fg);
            if (cp.getRenderer() instanceof BarRenderer br) {
                br.setBarPainter(new StandardBarPainter());
                br.setShadowVisible(false);
                for (int i = 0; i < SERIES_PALETTE.length; i++) {
                    Color c = (i == 1 && ThemeManager.isDarkMode()) ? new Color(0xD4, 0xD4, 0xD4) : SERIES_PALETTE[i];
                    br.setSeriesPaint(i, c);
                }
            }
        } else if (plot instanceof PiePlot<?> pp) {
            pp.setLabelBackgroundPaint(cardBg);
            pp.setLabelPaint(fg);
            pp.setLabelOutlinePaint(grid);
            pp.setShadowPaint(null);
        }
    }
}
