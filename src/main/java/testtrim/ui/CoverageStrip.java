package testtrim.ui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.List;
import javax.swing.JComponent;

/**
 * One cell per requirement, coloured by when it became covered: before this step (green),
 * in this step (amber), still uncovered (empty), or not coverable at all (red outline).
 */
final class CoverageStrip extends JComponent {

    private static final int CELL = 34;
    private static final int GAP = 4;

    private List<String> requirements = List.of();
    private long coveredBefore;
    private long coveredNow;
    private long uncoverable;

    void show(List<String> requirements, long coveredBefore, long coveredNow, long uncoverable) {
        this.requirements = requirements;
        this.coveredBefore = coveredBefore;
        this.coveredNow = coveredNow;
        this.uncoverable = uncoverable;
        revalidate();
        repaint();
    }

    private int perRow() {
        return Math.max(1, (Math.max(getWidth(), CELL) + GAP) / (CELL + GAP));
    }

    @Override
    public Dimension getPreferredSize() {
        int width = getWidth() > 0 ? getWidth() : 12 * (CELL + GAP);
        int perRow = Math.max(1, (width + GAP) / (CELL + GAP));
        int rows = Math.max(1, (requirements.size() + perRow - 1) / perRow);
        return new Dimension(Math.min(requirements.size(), perRow) * (CELL + GAP), rows * (CELL + GAP));
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setFont(Theme.MONO_SMALL);
        FontMetrics fm = g2.getFontMetrics();
        int perRow = perRow();
        for (int j = 0; j < requirements.size(); j++) {
            int x = (j % perRow) * (CELL + GAP);
            int y = (j / perRow) * (CELL + GAP);
            long bit = 1L << j;
            Color fill;
            Color ink;
            if ((coveredBefore & bit) != 0) {
                fill = Theme.GREEN_SOFT;
                ink = Theme.GREEN;
            } else if ((coveredNow & bit) != 0) {
                fill = Theme.AMBER_SOFT;
                ink = Theme.AMBER;
            } else {
                fill = Theme.SURFACE_RAISED;
                ink = Theme.TEXT_FAINT;
            }
            g2.setColor(fill);
            g2.fillRoundRect(x, y, CELL, CELL, 8, 8);
            if ((uncoverable & bit) != 0) {
                g2.setColor(Theme.RED);
                g2.drawRoundRect(x, y, CELL - 1, CELL - 1, 8, 8);
                ink = Theme.RED;
            }
            String id = requirements.get(j);
            String shown = fm.stringWidth(id) > CELL - 4 ? id.substring(Math.max(0, id.length() - 3)) : id;
            g2.setColor(ink);
            g2.drawString(shown, x + (CELL - fm.stringWidth(shown)) / 2, y + (CELL - fm.getHeight()) / 2 + fm.getAscent());
        }
        g2.dispose();
    }
}
