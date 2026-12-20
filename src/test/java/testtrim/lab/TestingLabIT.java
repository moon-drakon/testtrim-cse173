package testtrim.lab;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;
import testtrim.algorithms.CoverAnalysis;
import testtrim.io.CsvWriter;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class TestingLabIT {

    private Path work;
    private LabTools tools;
    private TestingLab lab;
    private TestingLab.Original original;
    private TestingLab.Optimization optimization;

    @BeforeAll
    void runWorkflow(@TempDir Path dir) throws Exception {
        work = dir;
        tools = LabTools.locate();
        lab = new TestingLab(tools, work.resolve("checkout"), Duration.ofSeconds(120));
        lab.prepare(ExampleProject.CHECKOUT);
        original = lab.runOriginal();
        optimization = lab.collectAndOptimize(null);
    }

    @Test
    void originalSuiteRunsEveryDiscoveredTest() {
        JUnitRunner.RunResult run = original.run();
        assertEquals(17, run.outcomes().size());
        assertEquals(16, run.count(TestOutcome.Status.PASSED));
        assertEquals(1, run.count(TestOutcome.Status.DISABLED));
        assertFalse(original.blocked());
        TestOutcome skipped = run.outcomes().stream().filter(o -> o.status() == TestOutcome.Status.DISABLED).findFirst().orElseThrow();
        assertEquals("giftCardReducesPayable", skipped.id().method());
    }

    @Test
    void uncoveredLinesMapToTheRightSourceText() throws Exception {
        assertFalse(original.coverage().uncovered().isEmpty());
        for (SourceLine line : original.coverage().uncovered()) {
            String text = sourceLine(line);
            assertTrue(text.contains("Delivery zone is required"), line + " is " + text);
        }
        Set<SourceLine> lines = new TreeSet<>(original.coverage().covered());
        lines.retainAll(original.coverage().uncovered());
        assertTrue(lines.isEmpty());
    }

    @Test
    void everyLineInTheMatrixIsAnExecutableSourceLine() throws Exception {
        for (SourceLine line : optimization.matrix().baseline()) {
            assertFalse(sourceLine(line).isBlank(), line + " is blank");
            assertTrue(original.coverage().executable().contains(line));
        }
    }

    @Test
    void matrixCoversExactlyTheBaselineLines() {
        MeasuredMatrix matrix = optimization.matrix();
        Set<SourceLine> union = new TreeSet<>();
        matrix.testIds().forEach(id -> union.addAll(matrix.lines(id)));
        assertEquals(original.coverage().covered(), union);
        int merged = matrix.blocks().stream().mapToInt(b -> b.lines().size()).sum();
        assertEquals(matrix.baseline().size(), merged);
        assertEquals(16, matrix.testIds().size());
        assertTrue(matrix.blocks().size() <= 60);
    }

    @Test
    void allSubsetsHaveTheSameFeasibilityBeforeAndAfterCompression() {
        MeasuredMatrix matrix = optimization.matrix();
        List<String> ids = matrix.testIds();
        List<SourceLine> baseline = List.copyOf(matrix.baseline());
        List<java.util.BitSet> lineRows = ids.stream().map(id -> {
            java.util.BitSet row = new java.util.BitSet();
            matrix.lines(id).forEach(line -> row.set(baseline.indexOf(line)));
            return row;
        }).toList();
        int best = ids.size() + 1;
        int minima = 0;
        for (int subset = 0; subset < (1 << ids.size()); subset++) {
            java.util.BitSet covered = new java.util.BitSet();
            Set<String> blocks = new java.util.HashSet<>();
            for (int test = 0; test < ids.size(); test++) {
                if ((subset & (1 << test)) != 0) {
                    covered.or(lineRows.get(test));
                    blocks.addAll(optimization.model().coverageOf(test));
                }
            }
            boolean coversLines = covered.cardinality() == baseline.size();
            assertEquals(coversLines, blocks.size() == matrix.blocks().size(), "subset " + subset);
            int size = Integer.bitCount(subset);
            if (coversLines && size <= best) {
                if (size < best) {
                    best = size;
                    minima = 0;
                }
                minima++;
            }
        }
        assertEquals(optimization.exact().size(), best);
        assertEquals(10, best);
        assertEquals(1, minima);
    }

    @Test
    void solversReduceTheSuiteAndBothPassTheLineCheck() {
        assertTrue(optimization.exact().size() < optimization.matrix().testIds().size());
        assertTrue(optimization.exact().size() <= optimization.greedy().size());
        assertTrue(optimization.exactLines().valid());
        assertTrue(optimization.greedyLines().valid());
        assertTrue(CoverAnalysis.isInclusionMinimal(optimization.model(), optimization.exact().selectedIndices()));
    }

    @Test
    void reducedSuitesPassAndPreserveBaselineCoverage() throws Exception {
        for (var solution : List.of(optimization.exact(), optimization.greedy())) {
            TestingLab.ReducedCheck check = lab.verifyReduced(solution);
            assertTrue(check.allPassed(), solution.algorithmName());
            assertEquals(solution.size(), check.run().outcomes().size());
            assertTrue(check.missing().isEmpty(), "missing " + check.missing());
            assertTrue(check.extra().isEmpty(), "extra " + check.extra());
            assertEquals(optimization.matrix().baseline(), check.coverage().covered());
        }
    }

    @Test
    void faultCheckDetectionMatchesWhetherTheBoundaryTestWasKept() throws Exception {
        TestingLab.FaultCheck check = lab.faultCheck(ExampleProject.CHECKOUT_DEFECT, optimization.exact());
        assertTrue(check.originalDetects());
        boolean boundaryKept = optimization.exact().selectedIds().stream()
                .map(id -> optimization.matrix().test(id).method())
                .anyMatch("deliveryIsFreeFromExactlyTwoThousandTaka"::equals);
        assertEquals(boundaryKept, check.reducedDetects());
    }

    @Test
    void secondCollectionGivesTheSameMatrix() throws Exception {
        TestingLab again = new TestingLab(tools, work.resolve("again"), Duration.ofSeconds(120));
        again.prepare(ExampleProject.CHECKOUT);
        again.runOriginal();
        TestingLab.Optimization second = again.collectAndOptimize(null);
        assertEquals(CsvWriter.format(optimization.model()), CsvWriter.format(second.model()));
        assertEquals(lab.workspace().fingerprint(), again.workspace().fingerprint());
    }

    @Test
    void changedClassFilesAreDetected() throws Exception {
        Path copy = work.resolve("tamper");
        TestingLab tampered = new TestingLab(tools, copy, Duration.ofSeconds(120));
        Workspace workspace = tampered.prepare(ExampleProject.CHECKOUT);
        Path classFile = workspace.classes().resolve("shop").resolve("Money.class");
        byte[] bytes = Files.readAllBytes(classFile);
        bytes[bytes.length - 1] ^= 1;
        Files.write(classFile, bytes);
        LabException e = assertThrows(LabException.class, tampered::runOriginal);
        assertEquals(LabException.Kind.CLASS_MISMATCH, e.kind());
    }

    @Test
    void executionDataFromOtherClassFilesIsRejected() throws Exception {
        Workspace faulty = Workspace.create(ExampleProject.CHECKOUT_DEFECT, work.resolve("other"), tools);
        LabException e = assertThrows(LabException.class,
                () -> LineCoverage.analyze(faulty.classes(), original.run().execFile()));
        assertEquals(LabException.Kind.CLASS_MISMATCH, e.kind());
    }

    @Test
    void missingExecutionDataIsReported() {
        LabException e = assertThrows(LabException.class,
                () -> LineCoverage.analyze(lab.workspace().classes(), work.resolve("none.exec")));
        assertEquals(LabException.Kind.MISSING_EXECUTION_DATA, e.kind());
    }

    @Test
    void aTestRunThatExceedsTheTimeoutIsStopped() {
        JUnitRunner quick = new JUnitRunner(tools, Duration.ofMillis(1));
        LabException e = assertThrows(LabException.class,
                () -> quick.run(lab.workspace(), null, null, work.resolve("timeout")));
        assertEquals(LabException.Kind.TIMEOUT, e.kind());
    }

    @Test
    void failedProcessDoesNotAcceptExistingReportOrExecutionData() throws Exception {
        Path reused = Files.createDirectories(work.resolve("stale").resolve("reports")).getParent();
        Files.copy(original.run().execFile(), reused.resolve("jacoco.exec"));
        Path report = original.run().log().getParent().resolve("reports/TEST-junit-jupiter.xml");
        Files.copy(report, reused.resolve("reports/TEST-junit-jupiter.xml"));
        LabTools broken = new LabTools(tools.jacocoAgent(), reused.resolve("missing-console.jar"), tools.java());
        LabException e = assertThrows(LabException.class, () -> new JUnitRunner(broken, Duration.ofSeconds(30))
                .run(lab.workspace(), null, reused.resolve("jacoco.exec"), reused));
        assertEquals(LabException.Kind.PROCESS_ERROR, e.kind());
        assertTrue(Files.exists(reused.resolve("jacoco.exec")));
    }

    @Test
    void selectingATestThatDoesNotExistIsAnError() {
        JUnitRunner runner = new JUnitRunner(tools, Duration.ofSeconds(120));
        LabException e = assertThrows(LabException.class, () -> runner.run(lab.workspace(),
                List.of(new TestCaseId("shop.CartTest", "noSuchTest")), null, work.resolve("missing")));
        assertTrue(e.kind() == LabException.Kind.NO_TESTS_FOUND || e.kind() == LabException.Kind.PROCESS_ERROR,
                e.kind() + ": " + e.getMessage());
    }

    @Test
    void abortedTestsAreUnexpectedAndCancellationStopsTheChildJvm() throws Exception {
        Workspace fixture = Workspace.create(ExampleProject.CHECKOUT, work.resolve("lifecycle-fixture"), tools);
        Path source = fixture.root().resolve("LifecycleTest.java");
        Files.writeString(source, """
                package shop;
                import java.nio.file.Files;
                import java.nio.file.Path;
                import org.junit.jupiter.api.Assumptions;
                import org.junit.jupiter.api.Test;
                class LifecycleTest {
                    @Test void aborts() { Assumptions.assumeTrue(false, "intentional abort for regression test"); }
                    @Test void waitForCancellation() throws Exception {
                        Files.writeString(Path.of("pid.txt"), Long.toString(ProcessHandle.current().pid()));
                        Thread.sleep(120_000);
                    }
                }
                """);
        int compiled = javax.tools.ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "-proc:none", "-cp", tools.junitConsole().toString(),
                "-d", fixture.testClasses().toString(), source.toString());
        assertEquals(0, compiled);

        JUnitRunner runner = new JUnitRunner(tools, Duration.ofSeconds(90));
        var aborted = runner.run(fixture, List.of(new TestCaseId("shop.LifecycleTest", "aborts")),
                null, work.resolve("aborted"));
        assertEquals(TestOutcome.Status.SKIPPED, aborted.outcomes().getFirst().status());
        assertTrue(new TestingLab.Original(aborted, original.coverage()).blocked());

        Path runs = Files.createDirectories(work.resolve("cancelled"));
        var outcome = new java.util.concurrent.CompletableFuture<LabException.Kind>();
        Thread thread = Thread.ofPlatform().daemon().start(() -> {
            try {
                runner.run(fixture, List.of(new TestCaseId("shop.LifecycleTest", "waitForCancellation")), null, runs);
                outcome.completeExceptionally(new AssertionError("The test JVM was not cancelled"));
            } catch (LabException e) {
                outcome.complete(e.kind());
            }
        });

        long pid = 0;
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(40);
        try {
            while (pid == 0 && System.nanoTime() < deadline && !outcome.isDone()) {
                try (var paths = Files.walk(runs)) {
                    Path marker = paths.filter(f -> f.getFileName().toString().equals("pid.txt"))
                            .findFirst().orElse(null);
                    if (marker != null && Files.size(marker) > 0) {
                        pid = Long.parseLong(Files.readString(marker));
                    }
                }
                if (pid == 0) {
                    Thread.sleep(50);
                }
            }
            assertTrue(pid > 0, "Child JVM did not start");
        } finally {
            thread.interrupt();
        }
        assertEquals(LabException.Kind.CANCELLED, outcome.get(10, java.util.concurrent.TimeUnit.SECONDS));
        assertFalse(ProcessHandle.of(pid).map(ProcessHandle::isAlive).orElse(false));
    }

    private String sourceLine(SourceLine line) throws Exception {
        Path file = lab.workspace().root().resolve("src/main/java").resolve(line.file());
        return Files.readAllLines(file, StandardCharsets.UTF_8).get(line.line() - 1);
    }
}
