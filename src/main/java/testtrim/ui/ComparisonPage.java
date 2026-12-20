package testtrim.ui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.List;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import testtrim.Format;
import testtrim.algorithms.CoverSolution;
import testtrim.algorithms.ExactSetCoverSolver;
import testtrim.algorithms.GreedyCoverSolver;
import testtrim.verification.CoverageVerifier;

final class ComparisonPage extends Page {

    static final String NAV = "Algorithm Comparison";

    private final Chip greedyCount = new Chip("–", Chip.Tone.AMBER);
    private final Chip exactCount = new Chip("–", Chip.Tone.GREEN);
    private final JPanel greedyChips = Ui.wrap(6, 6);
    private final JPanel exactChips = Ui.wrap(6, 6);
    private final JLabel greedyMetrics = Ui.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
    private final JLabel exactMetrics = Ui.label(" ", Theme.SMALL, Theme.TEXT_MUTED);

    private final DefaultTableModel stepModel = readOnly("#", "Test", "Gain", "Newly covered", "Left", "Ties");
    private final DefaultTableModel levelModel = readOnly("k", "C(n,k)", "Nodes", "Pruned", "Result");
    private final JTable stepTable = new JTable(stepModel);
    private final JTable levelTable = new JTable(levelModel);

    private final CoverageStrip strip = new CoverageStrip();
    private final JLabel stepLabel = Ui.label(" ", Theme.STRONG, Theme.TEXT);
    private final JLabel stepDetail = Ui.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
    private final FlatButton previous = FlatButton.secondary("Previous");
    private final FlatButton next = FlatButton.secondary("Next step");
    private final JLabel effort = Ui.label(" ", Theme.SMALL, Theme.TEXT_MUTED);

    private final CountBars bars = new CountBars();
    private final JLabel verdict = Ui.label(" ", Theme.HEADING, Theme.TEXT);
    private final JLabel verdictDetail = Ui.label(" ", Theme.SMALL, Theme.TEXT_MUTED);

    private int step;

    ComparisonPage(AppState state) {
        super(state, NAV, "Greedy and exact search side by side on the same relation");

        Ui.styleTable(stepTable);
        stepTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        stepTable.setFocusable(false);
        stepTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && stepTable.getSelectedRow() >= 0) {
                showStep(stepTable.getSelectedRow() + 1);
            }
        });
        int[] stepWidths = {44, 64, 64, 230, 56, 80};
        for (int c = 0; c < stepWidths.length; c++) {
            stepTable.getColumnModel().getColumn(c).setPreferredWidth(stepWidths[c]);
        }
        Ui.styleTable(levelTable);
        levelTable.setRowSelectionAllowed(false);
        int[] levelWidths = {44, 80, 80, 80, 150};
        for (int c = 0; c < levelWidths.length; c++) {
            levelTable.getColumnModel().getColumn(c).setPreferredWidth(levelWidths[c]);
        }

        previous.addActionListener(e -> showStep(step - 1));
        next.addActionListener(e -> showStep(step + 1));

        JPanel stepper = Ui.row(10);
        stepper.add(Ui.stack(2, stepLabel, stepDetail), BorderLayout.CENTER);
        stepper.add(Ui.buttons(previous, next), BorderLayout.EAST);

        JPanel greedyBody = new JPanel(new BorderLayout(0, 12));
        greedyBody.setOpaque(false);
        greedyBody.add(Ui.stack(8, greedyChips, greedyMetrics), BorderLayout.NORTH);
        greedyBody.add(tableBox(stepTable), BorderLayout.CENTER);
        greedyBody.add(Ui.stack(10, stepper, strip), BorderLayout.SOUTH);
        Card greedyCard = Card.titled("Greedy set cover", greedyCount, greedyBody);

        JPanel exactBody = new JPanel(new BorderLayout(0, 12));
        exactBody.setOpaque(false);
        exactBody.add(Ui.stack(8, exactChips, exactMetrics), BorderLayout.NORTH);
        exactBody.add(tableBox(levelTable), BorderLayout.CENTER);
        exactBody.add(effort, BorderLayout.SOUTH);
        Card exactCard = Card.titled("Exact subset search", exactCount, exactBody);

        JPanel columns = new JPanel(new GridLayout(1, 2, 14, 0));
        columns.setOpaque(false);
        columns.add(greedyCard);
        columns.add(exactCard);

        Card summary = new Card(new BorderLayout(24, 0));
        JPanel words = Ui.stack(6, Ui.caption("Test-count comparison"), verdict, verdictDetail);
        words.setPreferredSize(new Dimension(460, 10));
        summary.add(words, BorderLayout.WEST);
        summary.add(bars, BorderLayout.CENTER);

        JPanel body = new JPanel(new BorderLayout(0, 14));
        body.setOpaque(false);
        body.add(columns, BorderLayout.CENTER);
        body.add(summary, BorderLayout.SOUTH);
        setBody(body);
    }

    @Override
    String navLabel() {
        return NAV;
    }

    private static JComponent tableBox(JTable table) {
        Card box = new Card(new BorderLayout());
        box.setBorder(javax.swing.BorderFactory.createEmptyBorder(1, 1, 1, 1));
        box.add(Ui.scroll(table), BorderLayout.CENTER);
        box.setPreferredSize(new Dimension(10, 150));
        return box;
    }

    private static DefaultTableModel readOnly(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    @Override
    void refresh(Analysis a) {
        GreedyCoverSolver.Result g = a.greedy();
        ExactSetCoverSolver.Result e = a.exact();
        greedyCount.setText(g.size() + (g.size() == 1 ? " test" : " tests"), Chip.Tone.AMBER);
        exactCount.setText(e.size() + (e.size() == 1 ? " test" : " tests"), Chip.Tone.GREEN);
        chips(greedyChips, g.selectedIds(), Chip.Tone.AMBER);
        chips(exactChips, e.selectedIds(), Chip.Tone.GREEN);
        greedyMetrics.setText(metrics(g, a.greedyNanos(), a.greedyReport()));
        exactMetrics.setText(metrics(e, a.exactNanos(), a.exactReport()) + " · lower bound " + e.lowerBound());

        stepModel.setRowCount(0);
        for (GreedyCoverSolver.Step s : g.steps()) {
            stepModel.addRow(new Object[] {s.number(), s.testId(), "+" + s.gain(), String.join(", ", s.newlyCovered()),
                    s.uncoveredAfter(), s.tiedWith().isEmpty() ? "–" : String.join(", ", s.tiedWith())});
        }
        levelModel.setRowCount(0);
        for (ExactSetCoverSolver.Level level : e.levels()) {
            levelModel.addRow(new Object[] {level.k(), Format.count(level.combinations()),
                    level.skippedByBound() ? "–" : Format.count(level.work()),
                    level.skippedByBound() ? "–" : Format.count(level.pruned()),
                    level.skippedByBound() ? "below bound" : level.found() ? (a.feasible() ? "cover found" : "partial target covered") : "no cover"});
        }
        effort.setText("<html>Plain enumeration evaluated " + Format.count(a.plain().totalWork()) + " subsets in "
                + Format.duration(a.plainNanos()) + ". Pruned search reached " + Format.count(e.totalWork())
                + " nodes in " + Format.duration(a.exactNanos()) + ". Both return the same suite. Times are medians of "
                + Analysis.TIMED_RUNS + " runs on this machine.</html>");

        int n = a.model().testCount();
        bars.setBars(List.of(
                new CountBars.Bar("Original", n, Theme.NEUTRAL_BAR, null),
                new CountBars.Bar("Greedy", g.size(), Theme.AMBER, Format.reduction(n, g.size()) + " fewer"),
                new CountBars.Bar("Exact", e.size(), Theme.GREEN, Format.reduction(n, e.size()) + " fewer")));
        if (!a.feasible()) {
            verdict.setText("No suite covers the declared universe");
            verdict.setForeground(Theme.RED);
        } else if (a.gap() > 0) {
            verdict.setText("Greedy uses " + a.gap() + " more test" + (a.gap() == 1 ? "" : "s") + " than necessary");
            verdict.setForeground(Theme.AMBER);
        } else {
            verdict.setText("Greedy reaches the minimum on this dataset");
            verdict.setForeground(Theme.TEXT);
        }
        verdictDetail.setText((a.feasible() ? "" : "Coverable subset only. ") + n + " → " + g.size() + " (greedy) → " + e.size() + " (exact). Fewer tests is not the "
                + "same as proportionally less runtime.");
        showStep(g.steps().isEmpty() ? 0 : 1);
    }

    private void chips(JPanel panel, List<String> ids, Chip.Tone tone) {
        panel.removeAll();
        if (ids.isEmpty()) {
            panel.add(new Chip("empty suite", Chip.Tone.NEUTRAL));
        }
        for (String id : ids) {
            panel.add(new Chip(id, tone));
        }
        panel.revalidate();
        panel.repaint();
    }

    private static String metrics(CoverSolution solution, long nanos, CoverageVerifier.Report report) {
        return Format.duration(nanos) + " median · coverage " + report.coverageText()
                + (report.valid() ? " · verified" : solution.feasible() ? " · NOT a cover" : " · infeasible dataset");
    }

    private void showStep(int target) {
        Analysis a = state.analysis();
        List<GreedyCoverSolver.Step> steps = a.greedy().steps();
        step = Math.max(0, Math.min(target, steps.size()));
        long before = 0L;
        for (int k = 0; k < step - 1; k++) {
            before |= a.model().mask(steps.get(k).testIndex());
        }
        long now = step == 0 ? 0L : a.model().mask(steps.get(step - 1).testIndex()) & ~before;
        long uncoverable = a.model().universeMask() & ~a.model().coverableMask();
        strip.show(a.model().requirementIds(), before, now, uncoverable);
        if (step == 0) {
            stepLabel.setText(steps.isEmpty() ? "No steps needed" : "Before step 1");
            stepDetail.setText("Nothing selected yet.");
        } else {
            GreedyCoverSolver.Step s = steps.get(step - 1);
            stepLabel.setText("Step " + step + " of " + steps.size() + ": pick " + s.testId() + " (+" + s.gain() + ")");
            stepDetail.setText("Amber: new · green: earlier · " + s.uncoveredAfter() + " left"
                    + (s.tiedWith().isEmpty() ? "" : " · tie with " + String.join(", ", s.tiedWith())));
            if (stepTable.getSelectedRow() != step - 1) {
                stepTable.setRowSelectionInterval(step - 1, step - 1);
            }
        }
        previous.setEnabled(step > 0);
        next.setEnabled(step < steps.size());
    }
}
