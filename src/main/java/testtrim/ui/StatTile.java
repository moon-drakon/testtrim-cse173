package testtrim.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import javax.swing.BorderFactory;
import javax.swing.JLabel;

final class StatTile extends Card {

    private final JLabel value;
    private final JLabel detail;

    StatTile(String caption) {
        super(new BorderLayout(0, 4));
        setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        value = Ui.label("–", Theme.METRIC, Theme.TEXT);
        detail = Ui.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
        add(Ui.caption(caption), BorderLayout.NORTH);
        add(value, BorderLayout.CENTER);
        add(detail, BorderLayout.SOUTH);
    }

    void set(String text, Color color, String note) {
        value.setText(text);
        value.setForeground(color);
        detail.setText(note == null || note.isEmpty() ? " " : note);
    }
}
