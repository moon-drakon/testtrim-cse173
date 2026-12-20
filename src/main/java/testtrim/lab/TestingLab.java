package testtrim.lab;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import testtrim.algorithms.CoverSolution;
import testtrim.algorithms.ExactSetCoverSolver;
import testtrim.algorithms.GreedyCoverSolver;
import testtrim.model.CoverageModel;
import testtrim.verification.CoverageVerifier;

/**
 * The real-testing workflow: run the original JUnit suite, measure line coverage of every
 * passing test in its own JVM, minimise with greedy and exact set cover, rerun the reduced
 * suite and check that it covers exactly the baseline lines.
 */
public final class TestingLab {

    public interface Progress {
        void update(String message, int done, int total);
    }

    public record Original(JUnitRunner.RunResult run, LineCoverage.Snapshot coverage) {

        public boolean blocked() {
            return run.outcomes().stream().anyMatch(TestOutcome::blocksBaseline);
        }

        public List<TestCaseId> passing() {
            return run.outcomes().stream().filter(o -> o.status() == TestOutcome.Status.PASSED)
                    .map(TestOutcome::id).toList();
        }
    }

    public record Optimization(MeasuredMatrix matrix, CoverageModel model, GreedyCoverSolver.Result greedy,
                               ExactSetCoverSolver.Result exact, CoverageVerifier.Report greedyLines,
                               CoverageVerifier.Report exactLines) {
    }

    public record ReducedCheck(List<String> selectedIds, JUnitRunner.RunResult run, LineCoverage.Snapshot coverage,
                               SortedSet<SourceLine> missing, SortedSet<SourceLine> extra, boolean allPassed) {

        public boolean preserved() {
            return allPassed && missing.isEmpty() && extra.isEmpty();
        }
    }

    public record Timing(int repetitions, List<Long> originalNanos, List<Long> reducedNanos) {

        public long originalMedian() {
            return median(originalNanos);
        }

        public long reducedMedian() {
            return median(reducedNanos);
        }

        private static long median(List<Long> values) {
            long[] sorted = values.stream().mapToLong(Long::longValue).sorted().toArray();
            int n = sorted.length;
            return n % 2 == 1 ? sorted[n / 2] : (sorted[n / 2 - 1] + sorted[n / 2]) / 2;
        }
    }

    /** The original and a reduced suite, both run against a variant of the project with a known defect. */
    public record FaultCheck(ExampleProject variant, JUnitRunner.RunResult original, JUnitRunner.RunResult reduced) {

        public boolean originalDetects() {
            return original.anyFailed();
        }

        public boolean reducedDetects() {
            return reduced.anyFailed();
        }
    }

    private final LabTools tools;
    private final JUnitRunner runner;
    private final int workers;
    private final Path workDir;
    private Workspace workspace;
    private Original original;
    private Optimization optimization;

    public TestingLab(LabTools tools, Path workDir, Duration timeout) {
        this.tools = tools;
        this.runner = new JUnitRunner(tools, timeout);
        this.workDir = workDir;
        this.workers = Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors() / 2));
    }

    public static Path defaultWorkDir(ExampleProject project) throws IOException {
        return Files.createTempDirectory("testtrim-lab-" + project.id() + "-");
    }

    public Workspace prepare(ExampleProject project) throws LabException {
        workspace = null;
        original = null;
        optimization = null;
        JUnitRunner.checkCancelled();
        workspace = Workspace.create(project, workDir.resolve("project"), tools);
        return workspace;
    }

    public Original runOriginal() throws LabException {
        requireWorkspace();
        original = null;
        optimization = null;
        workspace.checkFingerprint();
        Path dir = workDir.resolve("runs").resolve("original");
        JUnitRunner.RunResult run = runner.run(workspace, null, dir.resolve("jacoco.exec"), dir);
        workspace.checkFingerprint();
        original = new Original(run, LineCoverage.analyze(workspace.classes(), run.execFile()));
        optimization = null;
        return original;
    }

    public Optimization collectAndOptimize(Progress progress) throws LabException {
        if (original == null) {
            throw new IllegalStateException("Run the original suite first");
        }
        if (original.blocked()) {
            throw new IllegalStateException("The original suite has unsuccessful tests; optimisation is blocked");
        }
        optimization = null;
        List<TestCaseId> passing = original.passing();
        if (passing.isEmpty()) {
            throw new LabException(LabException.Kind.NO_TESTS_FOUND, "No passing tests to measure.");
        }
        if (original.coverage().covered().isEmpty()) {
            throw new LabException(LabException.Kind.INCONSISTENT_COVERAGE, "The original suite measured no covered application lines.");
        }
        if (passing.size() > CoverageModel.MAX_TESTS) {
            throw new LabException(LabException.Kind.UNSUPPORTED_SIZE, passing.size()
                    + " passing tests; exact search supports at most " + CoverageModel.MAX_TESTS + ".");
        }
        Map<TestCaseId, SortedSet<SourceLine>> perTest = new ConcurrentHashMap<>();
        AtomicInteger done = new AtomicInteger();
        if (progress != null) {
            progress.update("Measuring " + passing.size() + " tests, each in its own JVM", 0, passing.size());
        }
        workspace.checkFingerprint();
        ExecutorService pool = Executors.newFixedThreadPool(workers);
        try {
            List<Future<?>> jobs = new ArrayList<>();
            for (int i = 0; i < passing.size(); i++) {
                TestCaseId test = passing.get(i);
                Path dir = workDir.resolve("runs").resolve(String.format("isolated-%02d", i + 1));
                jobs.add(pool.submit(() -> {
                    JUnitRunner.RunResult run = runner.run(workspace, List.of(test), dir.resolve("jacoco.exec"), dir);
                    TestOutcome outcome = run.outcomes().get(0);
                    if (outcome.status() != TestOutcome.Status.PASSED) {
                        throw new LabException(LabException.Kind.INCONSISTENT_COVERAGE, test.selector()
                                + " passed in the full suite but was " + outcome.status() + " when run alone: "
                                + outcome.message());
                    }
                    perTest.put(test, new TreeSet<>(LineCoverage.analyze(workspace.classes(), run.execFile()).covered()));
                    int finished = done.incrementAndGet();
                    if (progress != null) {
                        progress.update("Measured " + test.simpleName(), finished, passing.size());
                    }
                    return null;
                }));
            }
            for (Future<?> job : jobs) {
                try {
                    job.get();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new LabException(LabException.Kind.CANCELLED, "Coverage collection cancelled");
                } catch (ExecutionException e) {
                    if (e.getCause() instanceof LabException lab) {
                        throw lab;
                    }
                    throw new LabException(LabException.Kind.PROCESS_ERROR, "Coverage run failed: " + e.getCause(), e.getCause());
                }
            }
        } finally {
            pool.shutdownNow();
            boolean interrupted = Thread.interrupted();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            try {
                while (!pool.isTerminated() && System.nanoTime() < deadline) {
                    try {
                        pool.awaitTermination(Math.max(1, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
                    } catch (InterruptedException e) {
                        interrupted = true;
                    }
                }
            } finally {
                if (interrupted) {
                    Thread.currentThread().interrupt();
                }
            }
        }
        JUnitRunner.checkCancelled();
        if (progress != null) {
            progress.update("Solving", passing.size(), passing.size());
        }
        workspace.checkFingerprint();
        MeasuredMatrix matrix = MeasuredMatrix.build(perTest, original.coverage());
        CoverageModel model = matrix.toModel(workspace.project().id() + "-measured");
        GreedyCoverSolver.Result greedy = new GreedyCoverSolver().solve(model);
        ExactSetCoverSolver.Result exact = new ExactSetCoverSolver().solve(model);
        CoverageVerifier verifier = new CoverageVerifier();
        optimization = new Optimization(matrix, model, greedy, exact,
                verifier.verify(matrix.baselineLabels(), matrix.lineRelation(), greedy.selectedIds()),
                verifier.verify(matrix.baselineLabels(), matrix.lineRelation(), exact.selectedIds()));
        return optimization;
    }

    public ReducedCheck verifyReduced(CoverSolution solution) throws LabException {
        if (optimization == null) {
            throw new IllegalStateException("Collect coverage first");
        }
        List<String> ids = solution.selectedIds();
        List<TestCaseId> selection = new ArrayList<>();
        ids.forEach(id -> selection.add(optimization.matrix().test(id)));
        Path dir = workDir.resolve("runs").resolve("reduced-" + solution.algorithmName().toLowerCase());
        workspace.checkFingerprint();
        JUnitRunner.RunResult run;
        LineCoverage.Snapshot coverage;
        if (selection.isEmpty()) {
            run = new JUnitRunner.RunResult(List.of(), 0, null, null);
            coverage = new LineCoverage.Snapshot(new TreeSet<>(), original.coverage().executable());
        } else {
            run = runner.run(workspace, selection, dir.resolve("jacoco.exec"), dir);
            coverage = LineCoverage.analyze(workspace.classes(), run.execFile());
        }
        workspace.checkFingerprint();
        SortedSet<SourceLine> missing = new TreeSet<>(optimization.matrix().baseline());
        missing.removeAll(coverage.covered());
        SortedSet<SourceLine> extra = new TreeSet<>(coverage.covered());
        extra.removeAll(optimization.matrix().baseline());
        boolean allPassed = run.outcomes().size() == selection.size()
                && run.outcomes().stream().allMatch(o -> o.status() == TestOutcome.Status.PASSED);
        return new ReducedCheck(ids, run, coverage, missing, extra, allPassed);
    }

    /** Wall time of the original and the reduced suite, each in a fresh JVM without the coverage agent. */
    public static final int MAX_TIMING_REPETITIONS = 30;

    public Timing time(CoverSolution solution, int repetitions, Progress progress) throws LabException {
        if (repetitions < 1 || repetitions > MAX_TIMING_REPETITIONS) {
            throw new IllegalArgumentException("Timing repetitions must be between 1 and " + MAX_TIMING_REPETITIONS + ".");
        }
        if (optimization == null) {
            throw new IllegalStateException("Collect coverage first");
        }
        workspace.checkFingerprint();
        List<TestCaseId> selection = new ArrayList<>();
        solution.selectedIds().forEach(id -> selection.add(optimization.matrix().test(id)));
        List<Long> originalTimes = new ArrayList<>();
        List<Long> reducedTimes = new ArrayList<>();
        for (int i = 0; i < repetitions; i++) {
            if (Thread.currentThread().isInterrupted()) {
                throw new LabException(LabException.Kind.CANCELLED, "Timing cancelled");
            }
            if (progress != null) {
                progress.update("Timing run " + (i + 1) + " of " + repetitions, i, repetitions);
            }
            Path dir = workDir.resolve("runs").resolve("timing-" + i);
            JUnitRunner.RunResult full = runner.run(workspace, null, null, dir.resolve("original"));
            JUnitRunner.validateIdentities(original.run().outcomes().stream().map(TestOutcome::id).toList(), full.outcomes());
            JUnitRunner.RunResult reduced = runner.run(workspace, selection, null, dir.resolve("reduced"));
            if (full.outcomes().stream().anyMatch(TestOutcome::blocksBaseline)
                    || !full.outcomes().stream().filter(o -> o.status() == TestOutcome.Status.PASSED)
                            .map(TestOutcome::id).toList().equals(original.passing())
                    || reduced.count(TestOutcome.Status.PASSED) != selection.size()) {
                throw new LabException(LabException.Kind.PROCESS_ERROR, "Timing run did not reproduce the expected test outcomes.");
            }
            originalTimes.add(full.wallNanos());
            reducedTimes.add(reduced.wallNanos());
        }
        workspace.checkFingerprint();
        return new Timing(repetitions, List.copyOf(originalTimes), List.copyOf(reducedTimes));
    }

    public FaultCheck faultCheck(ExampleProject variant, CoverSolution solution) throws LabException {
        if (optimization == null) {
            throw new IllegalStateException("Collect coverage first");
        }
        List<TestCaseId> selection = new ArrayList<>();
        solution.selectedIds().forEach(id -> selection.add(optimization.matrix().test(id)));
        Workspace faulty = Workspace.create(variant, workDir.resolve("variant-" + variant.id()), tools);
        Path dir = workDir.resolve("runs").resolve("fault-" + variant.id() + "-" + solution.algorithmName().toLowerCase());
        JUnitRunner.RunResult all = runner.run(faulty, null, null, dir.resolve("original"));
        JUnitRunner.RunResult reduced = selection.isEmpty()
                ? new JUnitRunner.RunResult(List.of(), 0, null, null)
                : runner.run(faulty, selection, null, dir.resolve("reduced"));
        JUnitRunner.validateIdentities(original.run().outcomes().stream().map(TestOutcome::id).toList(), all.outcomes());
        if (all.count(TestOutcome.Status.SKIPPED) > 0 || reduced.outcomes().stream()
                .anyMatch(o -> o.status() == TestOutcome.Status.SKIPPED || o.status() == TestOutcome.Status.DISABLED)) {
            throw new LabException(LabException.Kind.PROCESS_ERROR, "Fault check has a skipped or aborted test.");
        }
        faulty.checkFingerprint();
        return new FaultCheck(variant, all, reduced);
    }

    private void requireWorkspace() {
        if (workspace == null) {
            throw new IllegalStateException("Prepare a project first");
        }
    }

    public Workspace workspace() {
        return workspace;
    }

    public Original original() {
        return original;
    }

    public Optimization optimization() {
        return optimization;
    }

    public Path workDir() {
        return workDir;
    }
}
