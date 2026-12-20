package testtrim.ui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JTable;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import testtrim.Format;
import testtrim.algorithms.BoundComparison;
import testtrim.algorithms.CountingBound;
import testtrim.algorithms.DisjointSupportBound;
import testtrim.algorithms.ExhaustiveStudy;
import testtrim.algorithms.LowerBound;
import testtrim.algorithms.MaxBound;
import testtrim.io.SampleDatasets;
import testtrim.model.CoverageModel;

/** Exhaustive greedy-versus-exact study and the lower-bound comparison, run in the background. */
final class ResearchLabPage extends Page {

    static final String NAV = "Research Lab";

    private static final int[][] SHAPES = {{3, 4}, {3, 5}, {4, 3}, {4, 4}, {4, 5}, {5, 4}};

    private final FlatButton study = FlatButton.primary("Run exhaustive study");
    private final FlatButton bounds = FlatButton.secondary("Compare lower bounds");
    private final FlatButton cancel = FlatButton.secondary("Cancel");
    private final JProgressBar progress = new JProgressBar(0, 100);
    private final JLabel progressText = Ui.label("Idle", Theme.SMALL, Theme.TEXT_MUTED);
    private final DefaultTableModel studyRows = table("Shape", "Matrices", "Feasible", "Greedy worse",
            "Worse without a tie", "Greedy not inclusion-minimal", "Worst gap", "Time");
    private final DefaultTableModel boundRows = table("Source", "Instances", "Same subset", "Tighter root bound",
            "Fewer nodes", "More nodes", "Nodes before → after");
    private final JLabel boundStatus = Ui.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
    private final JLabel studyNote = Ui.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
    private SwingWorker<Void, Runnable> worker;

    ResearchLabPage(AppState state) {
        super(state, NAV, "Algorithm Research Lab · every Boolean matrix of small shapes, solved both ways");
        addAction(study);
        addAction(bounds);
        addAction(cancel);
        cancel.setEnabled(false);
        study.addActionListener(e -> runStudy());
        bounds.addActionListener(e -> runBounds());
        cancel.addActionListener(e -> {
            if (worker != null) {
                worker.cancel(true);
            }
        });

        progress.setBorderPainted(false);
        progress.setBackground(Theme.SURFACE_RAISED);
        progress.setForeground(Theme.GREEN);
        progress.setPreferredSize(new Dimension(10, 6));

        JTable studyTable = Ui.dataTable(studyRows, 70, 0, 0, 100, 140, 190, 84, 90);
        Card studyCard = Card.titled("Greedy versus exact, exhaustive", Ui.stack(10,
                Ui.paragraph("For each shape m × n the study builds all 2^(m·n) coverage matrices, keeps the feasible ones, "
                        + "and solves each with greedy and exact search. Exact search finds the true minimum, "
                        + "so every count below is a fact about these shapes, not a sample."),
                withHeight(Ui.scroll(studyTable), 220), studyNote));

        JTable boundTable = Ui.dataTable(boundRows, 0, 84, 100, 140, 100, 100, 180);
        Card boundCard = Card.titled("Lower bounds in exact search", Ui.stack(10,
                Ui.paragraph("Compares pruned exact search with the counting bound against the same search with "
                        + "max(counting, disjoint-support). Work is counted in search nodes for both. "
                        + "A valid bound can only remove nodes; the subset must stay the same."),
                withHeight(Ui.scroll(boundTable), 160), boundStatus));

        JPanel cards = new JPanel(new BorderLayout(0, 14));
        cards.setOpaque(false);
        cards.add(studyCard, BorderLayout.NORTH);
        cards.add(boundCard, BorderLayout.CENTER);

        JPanel body = new JPanel(new BorderLayout(0, 14));
        body.setOpaque(false);
        body.add(Ui.stack(6, progress, progressText), BorderLayout.NORTH);
        body.add(cards, BorderLayout.CENTER);
        setBody(body);
    }

    @Override
    String navLabel() {
        return NAV;
    }

    @Override
    void refresh(Analysis analysis) {
    }

    SwingWorker<Void, Runnable> startStudy() {
        runStudy();
        return worker;
    }

    SwingWorker<Void, Runnable> startBounds() {
        runBounds();
        return worker;
    }

    private void runStudy() {
        if (busy()) {
            return;
        }
        studyRows.setRowCount(0);
        studyNote.setText(" ");
        start(new Job() {
            private long matrices;
            private long worse;

            @Override
            void work() {
                for (int i = 0; i < SHAPES.length && !cancelled(); i++) {
                    int m = SHAPES[i][0];
                    int n = SHAPES[i][1];
                    int index = i;
                    post(() -> showProgress("Shape " + m + "×" + n + ": " + Format.count(1L << (m * n)) + " matrices",
                            index, SHAPES.length));
                    long start = System.nanoTime();
                    ExhaustiveStudy.Tally t = ExhaustiveStudy.run(m, n);
                    long nanos = System.nanoTime() - start;
                    matrices += t.matrices();
                    worse += t.greedyWorse();
                    post(() -> studyRows.addRow(new Object[] {m + "×" + n, Format.count(t.matrices()),
                            Format.count(t.feasible()), Format.count(t.greedyWorse()), Format.count(t.greedyWorseWithoutTie()),
                            Format.count(t.greedyNotInclusionMinimal()), t.worstGap(), Format.duration(nanos)}));
                }
                post(() -> {
                    showProgress("Exhaustive study finished", 1, 1);
                    studyNote.setText(Format.count(matrices) + " matrices in total; greedy used more tests than the minimum on "
                            + Format.count(worse) + " of them.");
                });
            }
        });
    }

    private void runBounds() {
        if (busy()) {
            return;
        }
        boundRows.setRowCount(0);
        boundStatus.setText(" ");
        start(new Job() {
            @Override
            void work() throws Exception {
                LowerBound bound = new MaxBound(new CountingBound(), new DisjointSupportBound());
                List<CoverageModel> samples = new ArrayList<>();
                for (SampleDatasets.Sample sample : SampleDatasets.ALL) {
                    samples.add(SampleDatasets.load(sample));
                }
                List<Object[]> sources = new ArrayList<>();
                sources.add(new Object[] {"Bundled samples", samples});
                for (int[] shape : new int[][] {{3, 4}, {4, 3}, {4, 4}}) {
                    sources.add(new Object[] {shape[0] + "×" + shape[1] + " feasible matrices",
                            BoundComparison.feasibleMatrices(shape[0], shape[1])});
                }
                for (int i = 0; i < sources.size() && !cancelled(); i++) {
                    String name = (String) sources.get(i)[0];
                    @SuppressWarnings("unchecked")
                    Iterable<CoverageModel> models = (Iterable<CoverageModel>) sources.get(i)[1];
                    int index = i;
                    post(() -> showProgress("Comparing bounds: " + name, index, sources.size()));
                    BoundComparison.Summary summary = BoundComparison.compare(models, bound);
                    if (!summary.available()) {
                        post(() -> {
                            boundStatus.setText("Not available: " + summary.unavailable());
                            boundStatus.setForeground(Theme.AMBER);
                            showProgress("Bound comparison unavailable", 1, 1);
                        });
                        return;
                    }
                    post(() -> boundRows.addRow(new Object[] {name, summary.instances(), summary.sameSubset(),
                            summary.tighterRootBound(), summary.fewerNodes(), summary.moreNodes(),
                            Format.count(summary.baselineNodes()) + " → " + Format.count(summary.enhancedNodes())}));
                }
                post(() -> {
                    boundStatus.setText("Bound used: " + bound.name() + ". Use the bounds command for paired median timings and pruned counts.");
                    boundStatus.setForeground(Theme.TEXT_MUTED);
                    showProgress("Bound comparison finished", 1, 1);
                });
            }
        });
    }

    private abstract static class Job {
        private Worker self;

        abstract void work() throws Exception;

        void post(Runnable action) {
            self.post(action);
        }

        boolean cancelled() {
            return self.isCancelled();
        }
    }

    private final class Worker extends SwingWorker<Void, Runnable> {
        private final Job job;

        Worker(Job job) {
            this.job = job;
            job.self = this;
        }

        void post(Runnable action) {
            publish(action);
        }

        @Override
        protected Void doInBackground() throws Exception {
            job.work();
            return null;
        }

        @Override
        protected void process(List<Runnable> actions) {
            if (worker == this && !isCancelled()) {
                actions.forEach(Runnable::run);
            }
        }

        @Override
        protected void done() {
            setBusy(false);
            try {
                get();
            } catch (CancellationException e) {
                showProgress("Cancelled", 0, 1);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (ExecutionException e) {
                progressText.setText("Error: " + e.getCause());
                progressText.setForeground(Theme.RED);
            }
        }
    }

    private void start(Job job) {
        setBusy(true);
        progressText.setForeground(Theme.TEXT_MUTED);
        worker = new Worker(job);
        worker.execute();
    }

    private boolean busy() {
        return worker != null && !worker.isDone();
    }

    private void setBusy(boolean value) {
        study.setEnabled(!value);
        bounds.setEnabled(!value);
        cancel.setEnabled(value);
    }

    private void showProgress(String message, int done, int total) {
        progress.setValue(total == 0 ? 0 : 100 * done / total);
        progressText.setText(message);
    }

    private static <T extends javax.swing.JComponent> T withHeight(T component, int height) {
        component.setPreferredSize(new Dimension(10, height));
        return component;
    }

    private static DefaultTableModel table(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }
}
