package testtrim.ui;

import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import javax.swing.JComponent;

/** A row of mutually exclusive options drawn as one control. */
public class Segmented extends JComponent {

    private static final int PAD = 14;
    private final List<String> options;
    private final List<IntConsumer> listeners = new ArrayList<>();
    private int selected;
    private int hover = -1;

    public Segmented(String... options) {
        this.options = List.of(options);
        setFont(Theme.BASE);
        setFocusable(true);
        Ui.showKeyboardFocus(this);
        Ui.bindKey(this, java.awt.event.KeyEvent.VK_LEFT, "previous-option",
                () -> setSelected(Math.max(0, selected - 1)));
        Ui.bindKey(this, java.awt.event.KeyEvent.VK_RIGHT, "next-option",
                () -> setSelected(Math.min(this.options.size() - 1, selected + 1)));
        Ui.bindKey(this, java.awt.event.KeyEvent.VK_HOME, "first-option", () -> setSelected(0));
        Ui.bindKey(this, java.awt.event.KeyEvent.VK_END, "last-option", () -> setSelected(this.options.size() - 1));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                int index = indexAt(e.getX());
                if (index >= 0 && isEnabled()) {
                    requestFocusInWindow();
                    setSelected(index);
                }
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                hover = indexAt(e.getX());
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hover = -1;
                repaint();
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    public void onChange(IntConsumer listener) {
        listeners.add(listener);
    }

    public int selected() {
        return selected;
    }

    public void setSelected(int index) {
        if (index != selected) {
            selected = index;
            repaint();
            listeners.forEach(listener -> listener.accept(index));
        }
    }

    private int segmentWidth(FontMetrics fm, int index) {
        return fm.stringWidth(options.get(index)) + 2 * PAD;
    }

    private int indexAt(int x) {
        FontMetrics fm = getFontMetrics(getFont());
        int left = 3;
        for (int i = 0; i < options.size(); i++) {
            int w = segmentWidth(fm, i);
            if (x >= left && x < left + w) {
                return i;
            }
            left += w;
        }
        return -1;
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(getFont());
        int width = 6;
        for (int i = 0; i < options.size(); i++) {
            width += segmentWidth(fm, i);
        }
        return new Dimension(width, 34);
    }

    @Override
    public Dimension getMaximumSize() {
        return getPreferredSize();
    }

    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setColor(Theme.SURFACE_RAISED);
        g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 9, 9);
        g2.setColor(Theme.BORDER);
        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 9, 9);
        g2.setFont(getFont());
        FontMetrics fm = g2.getFontMetrics();
        int left = 3;
        for (int i = 0; i < options.size(); i++) {
            int w = segmentWidth(fm, i);
            if (i == selected) {
                g2.setColor(Theme.SURFACE_HOVER);
                g2.fillRoundRect(left, 3, w, getHeight() - 7, 7, 7);
                g2.setColor(Theme.BORDER_STRONG);
                g2.drawRoundRect(left, 3, w, getHeight() - 7, 7, 7);
            }
            g2.setColor(i == selected ? Theme.TEXT : i == hover ? Theme.TEXT : Theme.TEXT_MUTED);
            int y = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
            g2.drawString(options.get(i), left + PAD, y);
            left += w;
        }
        if (hasFocus() && isEnabled()) {
            g2.setColor(Theme.GREEN);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
        }
        g2.dispose();
    }
}
