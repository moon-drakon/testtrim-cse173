package testtrim.ui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JComponent;

/** Horizontal bars comparing suite sizes on one shared scale. */
final class CountBars extends JComponent {

    record Bar(String label, int value, Color color, String note) {
    }

    private List<Bar> bars = new ArrayList<>();

    void setBars(List<Bar> bars) {
        this.bars = List.copyOf(bars);
        revalidate();
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(320, Math.max(1, bars.size()) * 38);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int max = 1;
        for (Bar bar : bars) {
            max = Math.max(max, bar.value());
        }
        g2.setFont(Theme.SMALL);
        FontMetrics small = g2.getFontMetrics();
        int labelWidth = 0;
        for (Bar bar : bars) {
            labelWidth = Math.max(labelWidth, small.stringWidth(bar.label()));
        }
        labelWidth += 16;
        int valueWidth = 120;
        int trackWidth = Math.max(40, getWidth() - labelWidth - valueWidth);
        int y = 0;
        for (Bar bar : bars) {
            int barHeight = 14;
            int top = y + 12;
            g2.setFont(Theme.SMALL);
            g2.setColor(Theme.TEXT_MUTED);
            g2.drawString(bar.label(), 0, top + barHeight - 2);
            g2.setColor(Theme.SURFACE_RAISED);
            g2.fillRoundRect(labelWidth, top, trackWidth, barHeight, barHeight, barHeight);
            int filled = bar.value() == 0 ? 0 : Math.max(barHeight, trackWidth * bar.value() / max);
            g2.setColor(bar.color());
            if (filled > 0) {
                g2.fillRoundRect(labelWidth, top, filled, barHeight, barHeight, barHeight);
            }
            g2.setFont(Theme.STRONG);
            g2.setColor(Theme.TEXT);
            String value = String.valueOf(bar.value());
            g2.drawString(value, labelWidth + trackWidth + 12, top + barHeight - 2);
            if (bar.note() != null) {
                g2.setFont(Theme.SMALL);
                g2.setColor(Theme.TEXT_FAINT);
                int offset = g2.getFontMetrics(Theme.STRONG).stringWidth(value) + 20;
                g2.drawString(bar.note(), labelWidth + trackWidth + offset, top + barHeight - 2);
            }
            y += 38;
        }
        g2.dispose();
    }
}
