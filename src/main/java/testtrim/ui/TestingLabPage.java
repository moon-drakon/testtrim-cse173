package testtrim.ui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.GridLayout;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JTable;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import testtrim.Format;
import testtrim.algorithms.CoverSolution;
import testtrim.lab.ExampleProject;
import testtrim.lab.JUnitRunner;
import testtrim.lab.LabException;
import testtrim.lab.LabTools;
import testtrim.lab.MeasuredMatrix;
import testtrim.lab.SourceLine;
import testtrim.lab.TestOutcome;
import testtrim.lab.TestingLab;
import testtrim.lab.Workspace;

/** Runs the bundled checkout project end to end: real JUnit runs, JaCoCo coverage, reduction, reruns. */
final class TestingLabPage extends Page {

    static final String NAV = "Testing Lab";

    private enum StepState {
        PENDING("Pending", Theme.TEXT_FAINT), RUNNING("Running", Theme.AMBER), DONE("Done", Theme.GREEN),
        FAILED("Failed", Theme.RED), BLOCKED("Blocked", Theme.RED), SKIPPED("Skipped", Theme.TEXT_FAINT);

        final String text;
        final Color color;

        StepState(String text, Color color) {
            this.text = text;
            this.color = color;
        }
    }

    private static final String[] STEPS = {
        "Compile the example project",
        "Run the original suite",
        "Measure coverage per test",
        "Solve with Greedy and Exact",
        "Rerun the reduced suites",
        "Run suites against the defect variant"
    };

    private final Navigator navigator;
    private final Segmented project = new Segmented("Checkout", "Checkout with defect");
    private final FlatButton run = FlatButton.primary("Run workflow");
    private final FlatButton cancel = FlatButton.secondary("Cancel");
    private final FlatButton timing = FlatButton.secondary("Measure timing");
    private final FlatButton exportMatrix = FlatButton.secondary("Export matrix CSV");
    private testtrim.model.CoverageModel measuredModel;
    private final FlatButton openMatrix = FlatButton.secondary("Open in Mathematics Lab");
    private final JLabel[] stepStatus = new JLabel[STEPS.length];
    private final JLabel[] stepDetail = new JLabel[STEPS.length];
    private final StepState[] states = new StepState[STEPS.length];
    private final JProgressBar progress = new JProgressBar(0, 100);
    private final JLabel progressText = Ui.label("Not started", Theme.SMALL, Theme.TEXT_MUTED);
    private final Card banner = new Card(new BorderLayout(0, 4));
    private final JLabel bannerTitle = Ui.label("Run the workflow to execute the real test suite", Theme.HEADING, Theme.TEXT);
    private final JLabel bannerDetail = Ui.label(
            "Each step runs real JUnit tests in a separate JVM with the JaCoCo agent. Nothing is precomputed.",
            Theme.SMALL, Theme.TEXT_MUTED);
    private final StatTile passed = new StatTile("Passed");
    private final StatTile failed = new StatTile("Unsuccessful");
    private final StatTile skipped = new StatTile("Disabled");
    private final StatTile lines = new StatTile("Measured lines");
    private final StatTile reduced = new StatTile("Exact suite");
    private final Segmented view = new Segmented("Test results", "Coverage matrix", "Reduction", "Fault check");
    private final CardLayout viewCards = new CardLayout();
    private final JPanel views = new JPanel(viewCards);
    private final DefaultTableModel outcomes = table("Test", "Status", "Time", "Message");
    private final DefaultTableModel tests = table("ID", "Test", "Lines");
    private final DefaultTableModel blocks = table("Block", "Lines", "Source lines", "Covered by");
    private final DefaultTableModel reduction = table("Suite", "Tests", "Selected", "Solver time", "Rerun passed", "Lines", "Missing", "Baseline");
    private final DefaultTableModel faults = table("Suite", "Tests", "Against the defect variant", "Failing tests");
    private final JLabel uncovered = Ui.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
    private final JLabel timingText = Ui.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
    private final JLabel selection = Ui.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
    private final JLabel faultNote = Ui.label(" ", Theme.SMALL, Theme.TEXT_MUTED);

    private LabWorker worker;
    private TestingLab lab;

    TestingLabPage(AppState state, Navigator navigator) {
        super(state, NAV, "Real Testing Lab · bundled checkout service with 17 JUnit tests");
        this.navigator = navigator;
        addAction(project);
        addAction(run);
        addAction(cancel);
        run.addActionListener(e -> startWorkflow());
        cancel.addActionListener(e -> cancelWork());
        timing.addActionListener(e -> startTiming());
        openMatrix.addActionListener(e -> openInMathematicsLab());
        exportMatrix.addActionListener(e -> {
            if (!running() && measuredModel != null) {
                navigator.exportMeasured(measuredModel);
            }
        });
        exportMatrix.setEnabled(false);
        cancel.setEnabled(false);
        timing.setEnabled(false);
        openMatrix.setEnabled(false);

        banner.add(bannerTitle, BorderLayout.NORTH);
        banner.add(bannerDetail, BorderLayout.CENTER);

        JPanel tiles = new JPanel(new GridLayout(1, 5, 12, 0));
        tiles.setOpaque(false);
        for (StatTile tile : List.of(passed, failed, skipped, lines, reduced)) {
            tile.set("–", Theme.TEXT_FAINT, " ");
            tiles.add(tile);
        }

        JPanel stepList = Ui.stack(4);
        for (int i = 0; i < STEPS.length; i++) {
            stepStatus[i] = Ui.label(" ", Theme.LABEL, Theme.TEXT_FAINT);
            stepDetail[i] = Ui.label(" ", Theme.SMALL, Theme.TEXT_FAINT);
            JPanel row = Ui.row(10);
            row.add(Ui.label(String.valueOf(i + 1), Theme.MONO_SMALL, Theme.TEXT_FAINT), BorderLayout.WEST);
            row.add(Ui.stack(2, Ui.label(STEPS[i], Theme.BASE, Theme.TEXT), stepDetail[i]), BorderLayout.CENTER);
            row.add(stepStatus[i], BorderLayout.EAST);
            row.setBorder(BorderFactory.createEmptyBorder(6, 0, 6, 0));
            stepList.add(row);
        }
        resetSteps();
        progress.setStringPainted(false);
        progress.setBorderPainted(false);
        progress.setBackground(Theme.SURFACE_RAISED);
        progress.setForeground(Theme.GREEN);
        progress.setPreferredSize(new Dimension(10, 6));
        Card workflow = Card.titled("Workflow", Ui.scroll(Ui.stack(8, stepList, progress, progressText)));
        workflow.setPreferredSize(new Dimension(330, 10));

        views.setOpaque(false);
        views.add(outcomeView(), "0");
        views.add(matrixView(), "1");
        views.add(reductionView(), "2");
        views.add(faultView(), "3");
        view.onChange(index -> viewCards.show(views, String.valueOf(index)));
        Card results = Card.titled("Measured checkout results", view, views);

        JPanel center = new JPanel(new BorderLayout(14, 0));
        center.setOpaque(false);
        center.add(workflow, BorderLayout.WEST);
        center.add(results, BorderLayout.CENTER);

        JPanel body = new JPanel(new BorderLayout(0, 14));
        body.setOpaque(false);
        body.add(Ui.stack(14, banner, tiles), BorderLayout.NORTH);
        body.add(center, BorderLayout.CENTER);
        body.add(Ui.stack(8, Ui.buttons(timing, openMatrix, exportMatrix),
                Ui.label("Preserving source-line coverage does not guarantee the same fault detection. "
                        + "The Fault check view shows a case where it does not.", Theme.SMALL, Theme.TEXT_FAINT)),
                BorderLayout.SOUTH);
        setBody(body);
    }

    @Override
    String navLabel() {
        return NAV;
    }

    @Override
    void refresh(Analysis analysis) {
    }

    boolean running() {
        return worker != null && !worker.isDone();
    }

    void shutdown(Runnable afterCleanup) {
        if (!running()) {
            afterCleanup.run();
            return;
        }
        worker.addPropertyChangeListener(event -> {
            if ("state".equals(event.getPropertyName()) && event.getNewValue() == SwingWorker.StateValue.DONE) {
                afterCleanup.run();
            }
        });
        cancelWork();
    }

    /** Starts the workflow for the given project; used by the screenshot tool and tests. */
    SwingWorker<Void, Runnable> start(ExampleProject example) {
        project.setSelected(example == ExampleProject.CHECKOUT ? 0 : 1);
        startWorkflow();
        return worker;
    }

    void showView(int index) {
        view.setSelected(index);
        viewCards.show(views, String.valueOf(index));
    }

    private void startWorkflow() {
        if (running()) {
            return;
        }
        ExampleProject example = project.selected() == 0 ? ExampleProject.CHECKOUT : ExampleProject.CHECKOUT_DEFECT;
        resetResults();
        setBusy(true);
        setBanner("Running " + example.title(), "Every test runs in a real JVM. This takes about a minute.", Theme.SURFACE, Theme.BORDER);
        worker = new LabWorker() {
            private int current = -1;

            @Override
            protected Void runTask() throws Exception {
                LabTools tools = LabTools.locate();
                Path dir = TestingLab.defaultWorkDir(example);
                TestingLab next = new TestingLab(tools, dir, JUnitRunner.DEFAULT_TIMEOUT);

                begin(0, "Extracting and compiling with javac --release 21");
                Workspace workspace = next.prepare(example);
                finish(0, StepState.DONE, "Classes " + workspace.fingerprintSummary());

                begin(1, "One JVM, JaCoCo agent attached");
                TestingLab.Original original = next.runOriginal();
                ui(() -> showOriginal(original));
                if (original.blocked()) {
                    long count = original.run().outcomes().stream().filter(TestOutcome::blocksBaseline).count();
                    finish(1, StepState.FAILED, count + " unsuccessful");
                    for (int i = 2; i < STEPS.length; i++) {
                        finish(i, StepState.BLOCKED, "Original suite must pass");
                    }
                    ui(() -> setBanner("Optimisation blocked: the original suite has " + count + " unsuccessful test"
                                    + (count == 1 ? "" : "s"),
                            "Review failures, errors and unexpected skips or aborts in Test results.",
                            Theme.RED_SOFT, Theme.RED));
                    ui(() -> showView(0));
                    return null;
                }
                finish(1, StepState.DONE, original.run().count(TestOutcome.Status.PASSED) + " passed in "
                        + Format.duration(original.run().wallNanos()));

                begin(2, "One JVM per passing test");
                TestingLab.Optimization optimization = next.collectAndOptimize((message, done, total) ->
                        ui(() -> showProgress(message, done, total)));
                finish(2, StepState.DONE, optimization.matrix().testIds().size() + " tests × "
                        + optimization.matrix().baseline().size() + " lines");
                ui(() -> showMatrix(optimization));

                begin(3, "Greedy and pruned exact search on the measured matrix");
                finish(3, StepState.DONE, "Greedy " + optimization.greedy().size() + ", exact "
                        + optimization.exact().size() + ", line check "
                        + (optimization.greedyLines().valid() && optimization.exactLines().valid() ? "valid" : "FAILED"));

                begin(4, "Rerun with JaCoCo and compare with the baseline");
                TestingLab.ReducedCheck greedyRun = next.verifyReduced(optimization.greedy());
                TestingLab.ReducedCheck exactRun = next.verifyReduced(optimization.exact());
                boolean preserved = greedyRun.preserved() && exactRun.preserved();
                finish(4, preserved ? StepState.DONE : StepState.FAILED,
                        preserved ? "Baseline preserved by both" : "Baseline NOT preserved");
                ui(() -> showReduction(original, optimization, greedyRun, exactRun));

                if (!preserved) {
                    finish(5, StepState.BLOCKED, "Reduced rerun verification failed");
                    ui(() -> {
                        setBanner("Reduced rerun verification failed",
                                "Review unsuccessful tests and missing or extra lines in Reduction.", Theme.RED_SOFT, Theme.RED);
                        showProgress("Verification failed", 0, 1);
                        showView(2);
                    });
                    return null;
                }

                if (example == ExampleProject.CHECKOUT) {
                    begin(5, "Full and reduced suites against " + ExampleProject.CHECKOUT_DEFECT.id());
                    TestingLab.FaultCheck greedyFault = next.faultCheck(ExampleProject.CHECKOUT_DEFECT, optimization.greedy());
                    TestingLab.FaultCheck exactFault = next.faultCheck(ExampleProject.CHECKOUT_DEFECT, optimization.exact());
                    finish(5, StepState.DONE, "Original " + (exactFault.originalDetects() ? "detects" : "misses")
                            + ", exact suite " + (exactFault.reducedDetects() ? "detects" : "misses"));
                    ui(() -> showFaults(optimization, greedyFault, exactFault));
                } else {
                    finish(5, StepState.SKIPPED, "Only for the passing checkout project");
                }
                ui(() -> {
                    lab = next;
                    showProgress("Finished", 1, 1);
                    setBanner("Reduced suites pass and cover the same " + optimization.matrix().baseline().size()
                                    + " baseline lines",
                            "Exact keeps " + optimization.exact().size() + " of " + optimization.matrix().testIds().size()
                                    + " tests. Coverage was measured in the reruns.",
                            Theme.GREEN_DEEP, Theme.GREEN_SOFT);
                    showView(2);
                });
                return null;
            }

            private void begin(int step, String detail) {
                current = step;
                ui(() -> {
                    setStep(step, StepState.RUNNING, detail);
                    progressText.setText(STEPS[step]);
                    progress.setIndeterminate(step != 2);
                });
            }

            private void finish(int step, StepState state, String detail) {
                ui(() -> setStep(step, state, detail));
            }

            private void ui(Runnable action) {
                publish(action);
            }

            @Override
            protected void process(List<Runnable> actions) {
                if (!cancellationRequested()) {
                    actions.forEach(Runnable::run);
                }
            }

            @Override
            protected void done() {
                setBusy(false);
                progress.setIndeterminate(false);
                try {
                    get();
                } catch (CancellationException e) {
                    markCurrent(current, "Cancelled");
                    setBanner("Workflow cancelled", "Running test processes were stopped.", Theme.SURFACE, Theme.BORDER);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    if (cancellationRequested()) {
                        markCurrent(current, "Cancelled");
                        showProgress("Cancelled", 0, 1);
                        setBanner("Workflow cancelled", "Test process cleanup finished.", Theme.SURFACE, Theme.BORDER);
                    } else {
                        markCurrent(current, "Error");
                        showError(e.getCause());
                    }
                }
                timing.setEnabled(lab != null && lab.optimization() != null);
                openMatrix.setEnabled(lab != null && lab.optimization() != null);
                exportMatrix.setEnabled(measuredModel != null && !cancellationRequested());
            }
        };
        worker.execute();
    }

    private void startTiming() {
        if (running() || lab == null || lab.optimization() == null) {
            return;
        }
        TestingLab current = lab;
        CoverSolution exact = current.optimization().exact();
        int repetitions = 5;
        setBusy(true);
        timingText.setText("Measuring...");
        worker = new LabWorker() {
            private TestingLab.Timing result;

            @Override
            protected Void runTask() throws Exception {
                publish(() -> progress.setIndeterminate(false));
                result = current.time(exact, repetitions, (message, done, total) ->
                        publish(() -> showProgress(message, done, total)));
                return null;
            }

            @Override
            protected void process(List<Runnable> actions) {
                if (!cancellationRequested()) {
                    actions.forEach(Runnable::run);
                }
            }

            @Override
            protected void done() {
                setBusy(false);
                progress.setIndeterminate(false);
                try {
                    get();
                    timingText.setText("Wall time per JVM run without the coverage agent, median of " + repetitions
                            + ": original " + Format.duration(result.originalMedian()) + ", exact suite "
                            + Format.duration(result.reducedMedian()) + ". Includes JVM start-up; solver time is separate.");
                    showProgress("Timing finished", 1, 1);
                } catch (CancellationException e) {
                    timingText.setText("Timing cancelled.");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    if (cancellationRequested()) {
                        timingText.setText("Timing cancelled.");
                        showProgress("Cancelled", 0, 1);
                    } else {
                        timingText.setText(" ");
                        showError(e.getCause());
                    }
                }
                showView(2);
            }
        };
        worker.execute();
    }

    private void cancelWork() {
        if (running()) {
            cancel.setEnabled(false);
            progressText.setText("Cancelling…");
            worker.requestCancellation();
        }
    }

    /** Interrupt the task without completing the Swing future before process cleanup finishes. */
    private abstract static class LabWorker extends SwingWorker<Void, Runnable> {
        private volatile boolean cancelled;
        private Thread taskThread;

        synchronized void requestCancellation() {
            cancelled = true;
            if (taskThread != null) {
                taskThread.interrupt();
            }
        }

        boolean cancellationRequested() {
            return cancelled;
        }

        @Override
        protected final Void doInBackground() throws Exception {
            synchronized (this) {
                taskThread = Thread.currentThread();
            }
            try {
                if (!cancelled) {
                    runTask();
                }
                if (cancelled) {
                    throw new LabException(LabException.Kind.CANCELLED, "Cancelled");
                }
                return null;
            } finally {
                synchronized (this) {
                    taskThread = null;
                }
            }
        }

        protected abstract Void runTask() throws Exception;
    }

    void openMeasured() {
        openInMathematicsLab();
    }

    private void openInMathematicsLab() {
        if (lab == null || lab.optimization() == null) {
            return;
        }
        MeasuredMatrix matrix = lab.optimization().matrix();
        navigator.loadMeasured(lab.optimization().model(), "measured: " + lab.workspace().project().id() + ", "
                + matrix.baseline().size() + " lines in " + matrix.blocks().size() + " blocks");
    }

    private void setBusy(boolean busy) {
        run.setEnabled(!busy);
        cancel.setEnabled(busy);
        project.setEnabled(!busy);
        timing.setEnabled(!busy && lab != null && lab.optimization() != null);
        openMatrix.setEnabled(!busy && lab != null && lab.optimization() != null);
        exportMatrix.setEnabled(!busy && measuredModel != null);
    }

    private void resetSteps() {
        for (int i = 0; i < STEPS.length; i++) {
            setStep(i, StepState.PENDING, " ");
        }
    }

    private void resetResults() {
        lab = null;
        measuredModel = null;
        resetSteps();
        for (DefaultTableModel model : List.of(outcomes, tests, blocks, reduction, faults)) {
            model.setRowCount(0);
        }
        for (StatTile tile : List.of(passed, failed, skipped, lines, reduced)) {
            tile.set("–", Theme.TEXT_FAINT, " ");
        }
        uncovered.setText(" ");
        selection.setText(" ");
        timingText.setText(" ");
        faultNote.setText(" ");
        showProgress("Starting", 0, 1);
    }

    private void setStep(int step, StepState state, String detail) {
        states[step] = state;
        stepStatus[step].setText(state.text);
        stepStatus[step].setForeground(state.color);
        stepDetail[step].setText(detail == null || detail.isBlank() ? " " : detail);
    }

    private void markCurrent(int step, String detail) {
        if (step >= 0 && states[step] == StepState.RUNNING) {
            setStep(step, StepState.FAILED, detail);
        }
    }

    private void showProgress(String message, int done, int total) {
        progress.setIndeterminate(false);
        progress.setValue(total == 0 ? 0 : 100 * done / total);
        progressText.setText(message + (total > 1 ? " (" + done + "/" + total + ")" : ""));
    }

    private void setBanner(String title, String detail, Color fill, Color stroke) {
        bannerTitle.setText(title);
        bannerDetail.setText(detail);
        banner.fill(fill).stroke(stroke);
    }

    private void showError(Throwable cause) {
        if (cause instanceof LabException lab) {
            setBanner(lab.kind().title(), lab.getMessage(), Theme.RED_SOFT, Theme.RED);
        } else {
            setBanner("Unexpected error", String.valueOf(cause), Theme.RED_SOFT, Theme.RED);
        }
    }

    private void showOriginal(TestingLab.Original original) {
        JUnitRunner.RunResult result = original.run();
        List<TestOutcome> ordered = new java.util.ArrayList<>(result.outcomes());
        ordered.sort(java.util.Comparator.comparing((TestOutcome o) -> !o.failed()));
        for (TestOutcome outcome : ordered) {
            outcomes.addRow(new Object[] {outcome.id().simpleName(), outcome.status().name(),
                    String.format("%.3f s", outcome.seconds()), outcome.message() == null ? "" : outcome.message()});
        }
        long fails = result.outcomes().stream().filter(TestOutcome::blocksBaseline).count();
        passed.set(String.valueOf(result.count(TestOutcome.Status.PASSED)), Theme.GREEN, result.outcomes().size() + " discovered");
        failed.set(String.valueOf(fails), fails == 0 ? Theme.TEXT : Theme.RED, fails == 0 ? "none" : "optimisation blocked");
        skipped.set(String.valueOf(result.count(TestOutcome.Status.DISABLED)), Theme.TEXT, "intentionally disabled");
        int covered = original.coverage().covered().size();
        int executable = original.coverage().executable().size();
        lines.set(covered + "/" + executable, Theme.TEXT, "executable source lines");
        uncovered.setText("Not covered by the original suite: " + labels(original.coverage().uncovered())
                + ". These lines are outside the optimisation target.");
    }

    void matrixExported(String fileName) {
        progressText.setText("Exported " + fileName);
    }

    private void showMatrix(TestingLab.Optimization optimization) {
        measuredModel = optimization.model();
        MeasuredMatrix matrix = optimization.matrix();
        for (String id : matrix.testIds()) {
            tests.addRow(new Object[] {id, matrix.test(id).simpleName(), matrix.lines(id).size()});
        }
        for (MeasuredMatrix.Block block : matrix.blocks()) {
            blocks.addRow(new Object[] {block.id(), block.lines().size(), labels(block.lines()), String.join(", ", block.tests())});
        }
    }

    private void showReduction(TestingLab.Original original, TestingLab.Optimization optimization,
                               TestingLab.ReducedCheck greedyRun, TestingLab.ReducedCheck exactRun) {
        int baseline = optimization.matrix().baseline().size();
        int all = optimization.matrix().testIds().size();
        reduction.addRow(new Object[] {"Original", all, "all passing tests", "–",
                original.run().count(TestOutcome.Status.PASSED) + "/" + all, baseline, 0, "Baseline"});
        addReducedRow("Greedy", optimization.greedy(), greedyRun);
        addReducedRow("Exact", optimization.exact(), exactRun);
        selection.setText("<html>Greedy, in pick order: " + String.join(", ", optimization.greedy().selectedIds())
                + "<br>Exact, in ID order: " + String.join(", ", optimization.exact().selectedIds())
                + "<br>Greedy is inclusion-minimal: "
                + (testtrim.algorithms.CoverAnalysis.isInclusionMinimal(optimization.model(), optimization.greedy().selectedIndices())
                        ? "yes" : "no") + "</html>");
        reduced.set(String.valueOf(optimization.exact().size()), exactRun.preserved() ? Theme.GREEN : Theme.RED,
                Format.reduction(all, optimization.exact().size()) + " fewer tests");
    }

    private void addReducedRow(String name, CoverSolution solution, TestingLab.ReducedCheck check) {
        long passedCount = check.run().count(TestOutcome.Status.PASSED);
        reduction.addRow(new Object[] {name, solution.size(), String.join(", ", solution.selectedIds()),
                Format.duration(solution.elapsedNanos()), passedCount + "/" + check.run().outcomes().size(),
                check.coverage().covered().size(), check.missing().size(),
                check.preserved() ? "Preserved" : check.allPassed() ? "NOT preserved" : "NOT passed"});
        if (!check.preserved()) {
            timingText.setText(timingText.getText().strip() + " " + name + " missing: " + labels(check.missing())
                    + ". Extra: " + labels(check.extra()) + ". Unsuccessful: "
                    + check.run().outcomes().stream().filter(o -> o.status() != TestOutcome.Status.PASSED)
                            .map(o -> o.id().simpleName() + " (" + o.status() + ")").toList() + ".");
        }
    }

    private void showFaults(TestingLab.Optimization optimization, TestingLab.FaultCheck greedyFault,
                            TestingLab.FaultCheck exactFault) {
        faults.addRow(new Object[] {"Original", optimization.matrix().testIds().size(),
                exactFault.originalDetects() ? "Detects" : "Misses", failing(exactFault.original())});
        faults.addRow(new Object[] {"Greedy", optimization.greedy().size(),
                greedyFault.reducedDetects() ? "Detects" : "Misses", failing(greedyFault.reduced())});
        faults.addRow(new Object[] {"Exact", optimization.exact().size(),
                exactFault.reducedDetects() ? "Detects" : "Misses", failing(exactFault.reduced())});
        boolean lost = exactFault.originalDetects() && (!exactFault.reducedDetects() || !greedyFault.reducedDetects());
        faultNote.setText(lost
                ? "Equal measured line coverage did not preserve detection of this defect."
                : "This experiment checks detection of the free-delivery boundary defect.");
    }

    private static String failing(JUnitRunner.RunResult result) {
        List<String> names = result.outcomes().stream().filter(TestOutcome::failed).map(o -> o.id().simpleName()).toList();
        return names.isEmpty() ? "none" : String.join(", ", names);
    }

    private static String labels(java.util.Collection<SourceLine> sourceLines) {
        if (sourceLines.isEmpty()) {
            return "none";
        }
        List<String> parts = sourceLines.stream().map(SourceLine::label).toList();
        return parts.size() <= 4 ? String.join(", ", parts)
                : String.join(", ", parts.subList(0, 3)) + " and " + (parts.size() - 3) + " more";
    }

    private JPanel outcomeView() {
        JTable table = Ui.dataTable(outcomes, 0, 90, 70, 0);
        table.getColumnModel().getColumn(1).setCellRenderer(new ToneRenderer());
        return withNote(table, uncovered);
    }

    private JPanel matrixView() {
        JTable testTable = Ui.dataTable(tests, 50, 0, 56);
        JTable blockTable = Ui.dataTable(blocks, 56, 56, 0, 0);
        JPanel split = new JPanel(new GridBagLayout());
        split.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.BOTH;
        c.weighty = 1;
        c.weightx = 0.42;
        c.insets = new Insets(0, 0, 0, 12);
        split.add(Ui.scroll(testTable), c);
        c.weightx = 0.58;
        c.insets = new Insets(0, 0, 0, 0);
        split.add(Ui.scroll(blockTable), c);
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setOpaque(false);
        panel.add(split, BorderLayout.CENTER);
        panel.add(Ui.label("Lines covered by the same tests form one block. Covering every block = covering every line.",
                Theme.SMALL, Theme.TEXT_FAINT), BorderLayout.SOUTH);
        return panel;
    }

    private JPanel reductionView() {
        JTable table = Ui.dataTable(reduction, 74, 52, 0, 84, 100, 52, 66, 108);
        table.getColumnModel().getColumn(7).setCellRenderer(new ToneRenderer());
        return withNote(table, Ui.stack(8, selection, timingText));
    }

    private JPanel faultView() {
        JTable table = Ui.dataTable(faults, 80, 52, 190, 0);
        table.getColumnModel().getColumn(2).setCellRenderer(new ToneRenderer());
        return withNote(table, faultNote);
    }

    private static JPanel withNote(JTable table, javax.swing.JComponent note) {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setOpaque(false);
        panel.add(Ui.scroll(table), BorderLayout.CENTER);
        panel.add(note, BorderLayout.SOUTH);
        return panel;
    }

    private static DefaultTableModel table(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private static final class ToneRenderer extends Ui.PaddedRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focus, int row, int column) {
            super.getTableCellRendererComponent(table, value, selected, focus, row, column);
            String text = String.valueOf(value);
            setFont(Theme.STRONG);
            if (selected) {
                setForeground(Theme.TEXT);
            } else if (text.equals("PASSED") || text.equals("Preserved") || text.equals("Detects")) {
                setForeground(Theme.GREEN);
            } else if (text.equals("FAILED") || text.equals("ERROR") || text.startsWith("NOT") || text.equals("Misses")) {
                setForeground(Theme.RED);
            } else if (text.equals("SKIPPED") || text.equals("DISABLED")) {
                setForeground(Theme.AMBER);
            } else {
                setForeground(Theme.TEXT_MUTED);
            }
            return this;
        }
    }
}
