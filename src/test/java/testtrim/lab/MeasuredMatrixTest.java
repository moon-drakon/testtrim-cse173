package testtrim.lab;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import testtrim.algorithms.ExactSetCoverSolver;
import testtrim.model.CoverageModel;

class MeasuredMatrixTest {

    @Test
    void reportedTestIdentitiesMustMatchExactlyOnce() throws Exception {
        TestCaseId a = new TestCaseId("shop.Example", "a");
        TestCaseId b = new TestCaseId("shop.Example", "b");
        TestOutcome passed = new TestOutcome(a, TestOutcome.Status.PASSED, "", 0);
        TestOutcome skipped = new TestOutcome(b, TestOutcome.Status.SKIPPED, "", 0);
        JUnitRunner.validateIdentities(List.of(a, b), List.of(skipped, passed));
        assertThrows(LabException.class, () -> JUnitRunner.validateIdentities(List.of(a), List.of(skipped, passed)));
        assertThrows(LabException.class, () -> JUnitRunner.validateIdentities(List.of(a), List.of(passed, passed)));
        assertThrows(LabException.class, () -> JUnitRunner.validateIdentities(List.of(a, b), List.of(passed)));
        assertTrue(skipped.blocksBaseline());
        assertFalse(new TestOutcome(b, TestOutcome.Status.DISABLED, "expected", 0).blocksBaseline());
    }

    @Test
    void reducedRerunRequiresPassingTestsAndExactLineEquality() {
        var run = new JUnitRunner.RunResult(List.of(), 0, null, null);
        var snapshot = snapshot(lines(1, 2));
        assertTrue(new TestingLab.ReducedCheck(List.of(), run, snapshot, lines(), lines(), true).preserved());
        assertFalse(new TestingLab.ReducedCheck(List.of(), run, snapshot, lines(), lines(), false).preserved());
        assertFalse(new TestingLab.ReducedCheck(List.of(), run, snapshot, lines(3), lines(), true).preserved());
        assertFalse(new TestingLab.ReducedCheck(List.of(), run, snapshot, lines(), lines(3), true).preserved());
    }

    private static SortedSet<SourceLine> lines(int... numbers) {
        SortedSet<SourceLine> set = new TreeSet<>();
        for (int n : numbers) {
            set.add(new SourceLine("shop/A.java", n));
        }
        return set;
    }

    private static LineCoverage.Snapshot snapshot(SortedSet<SourceLine> covered, int... alsoExecutable) {
        SortedSet<SourceLine> executable = new TreeSet<>(covered);
        executable.addAll(lines(alsoExecutable));
        return new LineCoverage.Snapshot(covered, executable);
    }

    @Test
    void linesWithIdenticalCoverersFormOneBlock() throws Exception {
        Map<TestCaseId, SortedSet<SourceLine>> perTest = new LinkedHashMap<>();
        perTest.put(new TestCaseId("shop.ATest", "b"), lines(1, 2, 3));
        perTest.put(new TestCaseId("shop.ATest", "a"), lines(1, 2, 4));
        MeasuredMatrix matrix = MeasuredMatrix.build(perTest, snapshot(lines(1, 2, 3, 4), 9));
        assertEquals(List.of("T01", "T02"), matrix.testIds());
        assertEquals("a", matrix.test("T01").method());
        assertEquals(3, matrix.blocks().size());
        assertEquals(List.of(new SourceLine("shop/A.java", 1), new SourceLine("shop/A.java", 2)), matrix.blocks().get(0).lines());
        assertEquals(List.of("T01", "T02"), matrix.blocks().get(0).tests());
        assertEquals(lines(9), matrix.uncovered());
        CoverageModel model = matrix.toModel("m");
        assertEquals(2, new ExactSetCoverSolver().solve(model).size());
    }

    @Test
    void blockMinimumEqualsLineMinimum() throws Exception {
        Map<TestCaseId, SortedSet<SourceLine>> perTest = new LinkedHashMap<>();
        perTest.put(new TestCaseId("shop.ATest", "a"), lines(1, 2, 3, 4, 5));
        perTest.put(new TestCaseId("shop.ATest", "b"), lines(1, 2));
        perTest.put(new TestCaseId("shop.ATest", "c"), lines(3, 4, 5, 6));
        MeasuredMatrix matrix = MeasuredMatrix.build(perTest, snapshot(lines(1, 2, 3, 4, 5, 6)));
        ExactSetCoverSolver.Result exact = new ExactSetCoverSolver().solve(matrix.toModel("m"));
        assertEquals(List.of("T01", "T03"), exact.selectedIds());
        var report = new testtrim.verification.CoverageVerifier()
                .verify(matrix.baselineLabels(), matrix.lineRelation(), exact.selectedIds());
        assertEquals(true, report.valid());
    }

    @Test
    void perTestUnionDifferentFromSuiteIsRejected() {
        Map<TestCaseId, SortedSet<SourceLine>> perTest = Map.of(new TestCaseId("shop.ATest", "a"), lines(1));
        LabException e = assertThrows(LabException.class, () -> MeasuredMatrix.build(perTest, snapshot(lines(1, 2))));
        assertEquals(LabException.Kind.INCONSISTENT_COVERAGE, e.kind());
    }

    @Test
    void moreThanEighteenTestsIsUnsupported() {
        Map<TestCaseId, SortedSet<SourceLine>> perTest = new LinkedHashMap<>();
        for (int i = 0; i < 19; i++) {
            perTest.put(new TestCaseId("shop.ATest", "t" + i), lines(1));
        }
        LabException e = assertThrows(LabException.class, () -> MeasuredMatrix.build(perTest, snapshot(lines(1))));
        assertEquals(LabException.Kind.UNSUPPORTED_SIZE, e.kind());
    }

    @Test
    void junitReportParsesEveryOutcome(@TempDir Path dir) throws Exception {
        Path xml = dir.resolve("TEST-junit-jupiter.xml");
        Files.writeString(xml, """
                <?xml version="1.0" encoding="UTF-8"?>
                <testsuite name="JUnit Jupiter" tests="4">
                  <testcase name="ok()" classname="shop.ATest" time="0.01"/>
                  <testcase name="bad()" classname="shop.ATest" time="0.02">
                    <failure message="expected: &lt;0&gt; but was: &lt;6000&gt;" type="org.opentest4j.AssertionFailedError">trace</failure>
                  </testcase>
                  <testcase name="boom()" classname="shop.ATest" time="0"><error message="NPE">trace</error></testcase>
                  <testcase name="later()" classname="shop.ATest" time="0"><skipped message="not yet"/></testcase>
                </testsuite>
                """);
        List<TestOutcome> outcomes = JUnitRunner.parse(xml);
        assertEquals(List.of("bad", "boom", "later", "ok"), outcomes.stream().map(o -> o.id().method()).toList());
        assertEquals(TestOutcome.Status.FAILED, outcomes.get(0).status());
        assertEquals("expected: <0> but was: <6000>", outcomes.get(0).message());
        assertEquals(TestOutcome.Status.ERROR, outcomes.get(1).status());
        assertEquals(TestOutcome.Status.SKIPPED, outcomes.get(2).status());
        assertEquals("not yet", outcomes.get(2).message());
        assertEquals(TestOutcome.Status.PASSED, outcomes.get(3).status());
    }
}
