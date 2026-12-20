package testtrim.ui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.JComponent;

/** Small rounded label for IDs and statuses. Toggleable chips act as checkboxes. */
public class Chip extends JComponent {

    public enum Tone { NEUTRAL, GREEN, AMBER, RED }

    private String text;
    private Tone tone;
    private boolean toggleable;
    private boolean selected;
    private Runnable onToggle;

    public Chip(String text, Tone tone) {
        this.text = text;
        this.tone = tone;
        setFont(Theme.MONO_SMALL);
    }

    public static Chip toggle(String text, boolean selected, Runnable onToggle) {
        Chip chip = new Chip(text, Tone.NEUTRAL);
        chip.toggleable = true;
        chip.selected = selected;
        chip.onToggle = onToggle;
        chip.setFocusable(true);
        Ui.showKeyboardFocus(chip);
        Ui.bindKey(chip, java.awt.event.KeyEvent.VK_SPACE, "toggle", chip::toggle);
        Ui.bindKey(chip, java.awt.event.KeyEvent.VK_ENTER, "activate", chip::toggle);
        chip.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        chip.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (chip.isEnabled()) {
                    chip.requestFocusInWindow();
                    chip.toggle();
                }
            }
        });
        return chip;
    }

    private void toggle() {
        setSelected(!selected);
        onToggle.run();
    }

    public boolean isSelected() {
        return selected;
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
        repaint();
    }

    public String text() {
        return text;
    }

    public void setText(String text, Tone tone) {
        this.text = text;
        this.tone = tone;
        revalidate();
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(getFont());
        return new Dimension(fm.stringWidth(text) + 20, fm.getHeight() + 8);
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
        Color fill;
        Color edge;
        Color ink;
        Tone effective = toggleable ? (selected ? Tone.GREEN : Tone.NEUTRAL) : tone;
        switch (effective) {
            case GREEN -> {
                fill = Theme.GREEN_SOFT;
                edge = Theme.mix(Theme.GREEN_SOFT, Theme.GREEN, 0.45);
                ink = Theme.GREEN;
            }
            case AMBER -> {
                fill = Theme.AMBER_SOFT;
                edge = Theme.mix(Theme.AMBER_SOFT, Theme.AMBER, 0.45);
                ink = Theme.AMBER;
            }
            case RED -> {
                fill = Theme.RED_SOFT;
                edge = Theme.mix(Theme.RED_SOFT, Theme.RED, 0.45);
                ink = Theme.RED;
            }
            default -> {
                fill = Theme.SURFACE_RAISED;
                edge = Theme.BORDER_STRONG;
                ink = toggleable ? Theme.TEXT_MUTED : Theme.TEXT;
            }
        }
        int h = getHeight();
        g2.setColor(fill);
        g2.fillRoundRect(0, 0, getWidth() - 1, h - 1, h - 1, h - 1);
        g2.setColor(hasFocus() ? Theme.GREEN : edge);
        g2.drawRoundRect(0, 0, getWidth() - 1, h - 1, h - 1, h - 1);
        g2.setFont(getFont());
        FontMetrics fm = g2.getFontMetrics();
        g2.setColor(ink);
        g2.drawString(text, 10, (h - fm.getHeight()) / 2 + fm.getAscent());
        g2.dispose();
    }
}
