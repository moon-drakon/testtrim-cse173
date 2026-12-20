package testtrim.ui;

import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import testtrim.Format;
import testtrim.io.SampleDatasets;

final class DashboardPage extends Page {

    static final String NAV = "Dashboard";

    private final StatTile tests = new StatTile("Original suite");
    private final StatTile requirements = new StatTile("Requirements");
    private final StatTile greedy = new StatTile("Greedy");
    private final StatTile exact = new StatTile("Exact minimum");
    private final StatTile reduction = new StatTile("Reduction");
    private final StatTile verified = new StatTile("Verification");

    private final JLabel headline = Ui.label(" ", Theme.TITLE, Theme.TEXT);
    private final JTextArea story = Ui.paragraph(" ");
    private final CountBars bars = new CountBars();
    private final JLabel greedyCheck = Ui.label(" ", Theme.BASE, Theme.TEXT);
    private final JLabel exactCheck = Ui.label(" ", Theme.BASE, Theme.TEXT);
    private final JLabel proof = Ui.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
    private final JPanel reasons = Ui.stack(0);
    private final JLabel note = Ui.label(" ", Theme.SMALL, Theme.TEXT_FAINT);

    DashboardPage(AppState state, Navigator navigator) {
        super(state, NAV, "Overview of the loaded dataset");

        JPanel tiles = new JPanel(new GridLayout(1, 6, 12, 0));
        tiles.setOpaque(false);
        for (StatTile tile : List.of(tests, requirements, greedy, exact, reduction, verified)) {
            tiles.add(tile);
        }

        Card storyCard = new Card(new BorderLayout(0, 14));
        storyCard.add(Ui.stack(8, Ui.caption("Result"), headline, story), BorderLayout.NORTH);
        JPanel middle = new JPanel(new BorderLayout(0, 18));
        middle.setOpaque(false);
        middle.add(bars, BorderLayout.NORTH);
        middle.add(reasons, BorderLayout.CENTER);
        storyCard.add(middle, BorderLayout.CENTER);
        storyCard.add(proof, BorderLayout.SOUTH);

        FlatButton compare = FlatButton.primary("Open comparison");
        compare.addActionListener(e -> navigator.show(ComparisonPage.NAV));
        FlatButton verify = FlatButton.secondary("Verify a suite");
        verify.addActionListener(e -> navigator.show(VerificationPage.NAV));
        FlatButton open = FlatButton.secondary("Open CSV...");
        open.addActionListener(e -> navigator.openCsv());
        FlatButton demo = FlatButton.secondary("Load demonstration dataset");
        demo.addActionListener(e -> navigator.loadSample(SampleDatasets.ALL.get(0)));

        Card checks = Card.titled("Independent verification", Ui.stack(10,
                greedyCheck, exactCheck,
                Ui.paragraph("Checked with plain Java sets, separate from the solvers' bit masks. "
                        + "The check establishes coverage; exact search establishes the minimum.")));
        Card next = Card.titled("Actions", Ui.stack(10, compare, verify, open, demo));

        JPanel side = new JPanel(new GridBagLayout());
        side.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.fill = GridBagConstraints.BOTH;
        c.weightx = 1;
        c.insets = new Insets(0, 0, 12, 0);
        side.add(checks, c);
        c.insets = new Insets(0, 0, 0, 0);
        c.weighty = 1;
        side.add(next, c);

        JPanel lower = new JPanel(new GridBagLayout());
        lower.setOpaque(false);
        GridBagConstraints l = new GridBagConstraints();
        l.fill = GridBagConstraints.BOTH;
        l.weighty = 1;
        l.weightx = 0.66;
        l.insets = new Insets(0, 0, 0, 12);
        lower.add(storyCard, l);
        l.weightx = 0.34;
        l.insets = new Insets(0, 0, 0, 0);
        lower.add(side, l);

        note.setBorder(BorderFactory.createEmptyBorder(4, 2, 0, 0));

        JPanel body = new JPanel(new BorderLayout(0, 16));
        body.setOpaque(false);
        body.add(tiles, BorderLayout.NORTH);
        body.add(lower, BorderLayout.CENTER);
        body.add(note, BorderLayout.SOUTH);
        setBody(body);
    }

    @Override
    String navLabel() {
        return NAV;
    }

    @Override
    void refresh(Analysis a) {
        int n = a.model().testCount();
        note.setText(state.mode() == AppState.Mode.MEASURED
                ? "Requirements are blocks of source lines measured with JaCoCo. Equal line coverage does not imply "
                        + "equal fault detection."
                : "Coverage is checked against declared requirements only. "
                        + "A smaller suite with the same coverage may still detect fewer faults.");
        setSubtitle(state.mode().label + " · " + a.model().name() + " · " + state.source()
                + (state.dirty() ? " · unsaved changes" : ""));
        tests.set(String.valueOf(n), Theme.TEXT, "tests in the input");
        requirements.set(String.valueOf(a.model().requirementCount()), Theme.TEXT,
                a.model().relationSize() + " coverage pairs");
        greedy.set(String.valueOf(a.greedy().size()), a.gap() > 0 ? Theme.AMBER : Theme.TEXT,
                a.greedy().steps().size() + " greedy steps");
        if (a.feasible()) {
            exact.set(String.valueOf(a.exact().size()), Theme.GREEN,
                    a.exact().size() == 0 ? "empty suite suffices" : "no cover with " + (a.exact().size() - 1) + " exists");
            reduction.set(Format.reduction(n, a.exact().size()), Theme.TEXT, n + " → " + a.exact().size() + " tests");
        } else {
            exact.set(String.valueOf(a.exact().size()), Theme.AMBER, "for the coverable part only");
            reduction.set("n/a", Theme.TEXT_MUTED, "no suite covers U");
        }
        boolean bothValid = a.greedyReport().valid() && a.exactReport().valid();
        verified.set(bothValid ? "Valid" : a.feasible() ? "Check" : "Infeasible",
                bothValid ? Theme.GREEN : a.feasible() ? Theme.AMBER : Theme.RED,
                a.exactReport().coverageText() + " covered");

        if (!a.feasible()) {
            headline.setText("The dataset cannot be fully covered");
            headline.setForeground(Theme.RED);
            story.setText("No test covers " + Format.set(a.exact().uncoverable())
                    + ". Every suite fails the condition ∀r ∈ U ∃t ∈ S : r ∈ C(t). The figures below cover "
                    + "every coverable requirement.");
        } else if (a.gap() > 0 && a.greedyInclusionMinimal()) {
            headline.setText("Minimal does not mean minimum");
            headline.setForeground(Theme.TEXT);
            story.setText("Greedy kept " + a.greedy().size() + " tests, and none of them can be removed without "
                    + "losing coverage. Exact search still found a cover with " + a.exact().size() + " tests, "
                    + Format.set(a.exact().selectedIds()) + ".");
        } else if (a.gap() > 0) {
            headline.setText("Greedy kept a redundant test");
            headline.setForeground(Theme.AMBER);
            List<String> redundant = a.greedyContributions().stream().filter(c -> c.redundant())
                    .map(c -> c.testId()).toList();
            story.setText("After a tie, greedy picked " + Format.set(a.greedy().selectedIds()) + ". "
                    + Format.set(redundant) + " adds nothing the others do not already cover. "
                    + "The exact minimum is " + a.exact().size() + ".");
        } else {
            headline.setText("Greedy matches the minimum here");
            headline.setForeground(Theme.TEXT);
            story.setText("Both algorithms need " + a.exact().size() + " tests. Exact search ruled out every "
                    + "smaller subset, so this is optimal for the dataset.");
        }

        bars.setBars(List.of(
                new CountBars.Bar("Original suite", n, Theme.NEUTRAL_BAR, null),
                new CountBars.Bar("Greedy", a.greedy().size(), Theme.AMBER, Format.set(a.greedy().selectedIds())),
                new CountBars.Bar(a.feasible() ? "Exact minimum" : "Exact partial", a.exact().size(), Theme.GREEN, Format.set(a.exact().selectedIds()))));
        proof.setText("Exact search: lower bound " + a.exact().lowerBound() + ", "
                + Format.count(a.exact().totalWork()) + " search nodes, " + Format.count(a.exact().totalPruned())
                + " branches pruned, median time " + Format.duration(a.exactNanos()) + ".");

        explain(a);

        greedyCheck.setText(check("Greedy suite", a.greedyReport().valid(), a.greedyReport().coverageText()));
        greedyCheck.setForeground(a.greedyReport().valid() ? Theme.GREEN : Theme.RED);
        exactCheck.setText(check("Exact suite", a.exactReport().valid(), a.exactReport().coverageText()));
        exactCheck.setForeground(a.exactReport().valid() ? Theme.GREEN : Theme.RED);
    }

    private void explain(Analysis a) {
        reasons.removeAll();
        if (a.feasible() && a.exact().size() > 0) {
            reasons.add(Ui.caption("Why these numbers"));
            reasons.add(javax.swing.Box.createVerticalStrut(8));
            for (testtrim.algorithms.CoverAnalysis.Contribution c : a.greedyContributions()) {
                String text = c.redundant()
                        ? "Without " + c.testId() + ": nothing is lost, so the greedy suite is not inclusion-minimal."
                        : "Without " + c.testId() + ": " + String.join(", ", c.uniqueRequirements()) + " would be uncovered.";
                reasons.add(reason(text, c.redundant() ? Theme.AMBER : Theme.TEXT_MUTED));
            }
            int largest = 0;
            for (int i = 0; i < a.model().testCount(); i++) {
                largest = Math.max(largest, Long.bitCount(a.model().mask(i)));
            }
            int k = a.exact().size();
            String bound = k == a.exact().lowerBound()
                    ? "The largest test covers " + largest + " of " + a.model().requirementCount() + " requirements, so at least "
                    + a.exact().lowerBound() + " tests are needed, and " + Format.set(a.exact().selectedIds()) + " reaches that bound."
                    : "Every subset with fewer than " + k + " tests was checked and none covers U.";
            reasons.add(reason(bound, Theme.GREEN));
            if (!a.necessaryTests().isEmpty()) {
                boolean one = a.necessaryTests().size() == 1;
                reasons.add(reason("Every cover must contain " + Format.set(a.necessaryTests())
                        + (one ? ": it is the only test for some requirement." : ": each is the only test for some requirement."),
                        Theme.TEXT_MUTED));
            }
        }
        reasons.revalidate();
        reasons.repaint();
    }

    private static JLabel reason(String text, java.awt.Color color) {
        JLabel label = Ui.label(text, Theme.BASE, color);
        label.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 0));
        return label;
    }

    private static String check(String label, boolean valid, String coverage) {
        return label + "  ·  " + coverage + (valid ? "  ·  valid cover" : "  ·  not a cover");
    }
}
