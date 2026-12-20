package testtrim.ui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.BorderFactory;
import javax.swing.JButton;

public class FlatButton extends JButton {

    public enum Kind { PRIMARY, SECONDARY, GHOST }

    private final Kind kind;

    public FlatButton(String text, Kind kind) {
        super(text);
        this.kind = kind;
        setFont(kind == Kind.PRIMARY ? Theme.STRONG : Theme.BASE);
        setForeground(kind == Kind.PRIMARY ? Theme.GREEN_DEEP : Theme.TEXT);
        setContentAreaFilled(false);
        setFocusPainted(false);
        Ui.showKeyboardFocus(this);
        Ui.bindKey(this, java.awt.event.KeyEvent.VK_ENTER, "activate", this::doClick);
        setBorderPainted(false);
        setOpaque(false);
        setRolloverEnabled(true);
        setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    public static FlatButton primary(String text) {
        return new FlatButton(text, Kind.PRIMARY);
    }

    public static FlatButton secondary(String text) {
        return new FlatButton(text, Kind.SECONDARY);
    }

    public static FlatButton ghost(String text) {
        return new FlatButton(text, Kind.GHOST);
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(getFont());
        return new Dimension(fm.stringWidth(getText()) + 28, Math.max(34, fm.getHeight() + 14));
    }

    @Override
    public Dimension getMaximumSize() {
        return getPreferredSize();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        boolean hover = getModel().isRollover() && isEnabled();
        boolean pressed = getModel().isPressed();
        Color fill = switch (kind) {
            case PRIMARY -> pressed ? Theme.mix(Theme.GREEN, Color.BLACK, 0.15)
                    : hover ? Theme.mix(Theme.GREEN, Color.WHITE, 0.1) : Theme.GREEN;
            case SECONDARY -> hover ? Theme.SURFACE_HOVER : Theme.SURFACE_RAISED;
            case GHOST -> hover ? Theme.SURFACE_RAISED : null;
        };
        if (!isEnabled()) {
            fill = kind == Kind.GHOST ? null : Theme.SURFACE_RAISED;
        }
        int w = getWidth();
        int h = getHeight();
        if (fill != null) {
            g2.setColor(fill);
            g2.fillRoundRect(0, 0, w - 1, h - 1, 8, 8);
        }
        if (kind == Kind.SECONDARY) {
            g2.setColor(Theme.BORDER_STRONG);
            g2.drawRoundRect(0, 0, w - 1, h - 1, 8, 8);
        }
        if (hasFocus() && isEnabled()) {
            g2.setColor(kind == Kind.PRIMARY ? Theme.GREEN_DEEP : Theme.GREEN);
            g2.drawRoundRect(2, 2, w - 5, h - 5, 7, 7);
        }
        g2.setFont(getFont());
        FontMetrics fm = g2.getFontMetrics();
        g2.setColor(isEnabled() ? getForeground() : Theme.TEXT_FAINT);
        int x = (w - fm.stringWidth(getText())) / 2;
        int y = (h - fm.getHeight()) / 2 + fm.getAscent();
        g2.drawString(getText(), x, y);
        g2.dispose();
    }
}
