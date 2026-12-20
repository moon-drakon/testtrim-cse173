package testtrim.ui;

import java.awt.BorderLayout;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

abstract class Page extends JPanel {

    protected final AppState state;
    private final JPanel actions = Ui.flow(8);
    private final JLabel subtitle;

    Page(AppState state, String title, String subtitleText) {
        super(new BorderLayout(0, 20));
        this.state = state;
        setBackground(Theme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(26, 30, 26, 30));
        JPanel header = Ui.row(16);
        JPanel titles = Ui.stack(4, Ui.label(title, Theme.TITLE, Theme.TEXT),
                subtitle = Ui.label(subtitleText, Theme.BASE, Theme.TEXT_MUTED));
        header.add(titles, BorderLayout.WEST);
        header.add(actions, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);
        state.onChange(() -> refresh(state.analysis()));
    }

    abstract String navLabel();

    protected void setBody(JComponent body) {
        add(body, BorderLayout.CENTER);
    }

    protected void addAction(JComponent action) {
        actions.add(action);
    }

    protected void setSubtitle(String text) {
        subtitle.setText(text);
    }

    abstract void refresh(Analysis analysis);
}
