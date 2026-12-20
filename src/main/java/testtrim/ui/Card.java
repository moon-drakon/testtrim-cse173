package testtrim.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** Rounded surface panel. Optional title row with a right-aligned accessory. */
public class Card extends JPanel {

    private static final int ARC = 12;
    private Color fill = Theme.SURFACE;
    private Color stroke = Theme.BORDER;
    private Color accent;

    public Card() {
        this(new BorderLayout(0, 12));
    }

    public Card(LayoutManager layout) {
        super(layout);
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));
    }

    public static Card titled(String title, JComponent body) {
        return titled(title, null, body);
    }

    public static Card titled(String title, JComponent accessory, JComponent body) {
        Card card = new Card();
        JPanel header = Ui.row(0);
        JLabel label = Ui.label(title, Theme.HEADING, Theme.TEXT);
        header.add(label, BorderLayout.WEST);
        if (accessory != null) {
            header.add(accessory, BorderLayout.EAST);
        }
        card.add(header, BorderLayout.NORTH);
        card.add(body, BorderLayout.CENTER);
        return card;
    }

    public Card fill(Color color) {
        fill = color;
        repaint();
        return this;
    }

    public Card stroke(Color color) {
        stroke = color;
        repaint();
        return this;
    }

    /** Draws a 3 px bar on the left edge, used for status banners. */
    public Card accent(Color color) {
        accent = color;
        repaint();
        return this;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(fill);
        g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, ARC, ARC);
        g2.setColor(stroke);
        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, ARC, ARC);
        if (accent != null) {
            g2.setColor(accent);
            g2.fillRoundRect(0, 0, 4, getHeight() - 1, 4, 4);
        }
        g2.dispose();
        super.paintComponent(g);
    }
}
