package testtrim.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import testtrim.Datasets;

class CommandLineAppTest {

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();
    private final CommandLineApp app = new CommandLineApp(
            new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(err, true, StandardCharsets.UTF_8));

    private String out() {
        return out.toString(StandardCharsets.UTF_8);
    }

    private String err() {
        return err.toString(StandardCharsets.UTF_8);
    }

    @Test
    void solveFromAFileReportsBothSuites(@TempDir Path dir) throws Exception {
        Path csv = dir.resolve("demo.csv");
        Files.writeString(csv, Datasets.COUNTEREXAMPLE);

        assertEquals(CommandLineApp.OK, app.run("solve", csv.toString()));
        String text = out();
        assertTrue(text.contains("step 1: T1     +6"), text);
        assertTrue(text.contains("selected {T1, T2, T4}, 3 test(s), coverage 10/10, VERIFIED"), text);
        assertTrue(text.contains("k=2: C(4,2) = 6 subsets, 7 search nodes, 4 branches pruned -> cover found"), text);
        assertTrue(text.contains("selected {T3, T4}, 2 test(s), coverage 10/10, VERIFIED"), text);
        assertTrue(text.contains("Minimal does not mean minimum."), text);
        assertTrue(text.contains("4 -> 2 tests (50.0% fewer tests"), text);
    }

    @Test
    void solveABundledSampleByName() {
        assertEquals(CommandLineApp.OK, app.run("solve", "tie-break"));
        assertTrue(out().contains("(tie with T10)"));
    }

    @Test
    void infeasibleDatasetExitsWithCodeTwo() {
        assertEquals(CommandLineApp.INFEASIBLE, app.run("solve", "infeasible"));
        assertTrue(out().contains("INFEASIBLE: no test covers {R11}"));
        assertTrue(out().contains("Coverable subset only"), out());
        assertFalse(out().contains("Greedy suite is inclusion-minimal."), out());
    }

    @Test
    void verifyRejectsTheTamperedSuite() {
        assertEquals(CommandLineApp.INVALID, app.run("verify", "greedy-counterexample", "T3"));
        String text = out();
        assertTrue(text.contains("REJECTED"));
        assertTrue(text.contains("Missing: R6, R7, R8, R9, R10"));
    }

    @Test
    void verifyAcceptsTheExactSuiteAndReportsUnknownIds() {
        assertEquals(CommandLineApp.OK, app.run("verify", "greedy-counterexample", "T3,T4"));
        assertEquals(CommandLineApp.INVALID, app.run("verify", "greedy-counterexample", "T3,T4,T99"));
        assertTrue(out().contains("Unknown test IDs: T99"));
    }

    @Test
    void malformedFileGivesALineNumber(@TempDir Path dir) throws Exception {
        Path csv = dir.resolve("broken.csv");
        Files.writeString(csv, "requirements,R1\nT1,R2\n");
        assertEquals(CommandLineApp.INPUT_ERROR, app.run("solve", csv.toString()));
        assertTrue(err().contains("Line 2: Test T1 covers unknown requirement R2"), err());
    }

    @Test
    void missingFileAndBadUsage() {
        assertEquals(CommandLineApp.INPUT_ERROR, app.run("solve", "no-such-file.csv"));
        assertEquals(CommandLineApp.USAGE, app.run("verify", "only-one-argument"));
        assertEquals(CommandLineApp.USAGE, app.run("research", "5", "5"));
        assertEquals(CommandLineApp.USAGE, app.run("frobnicate"));
        assertEquals(CommandLineApp.OK, app.run("--help"));
    }

    @Test
    void invalidResearchShapesAreRejectedBeforeRunningAnyStudy() {
        assertEquals(CommandLineApp.USAGE, app.run("research", "3", "3", "1", "19"));
        assertEquals(CommandLineApp.USAGE, app.run("research", "65536", "65536"));
        assertTrue(err().contains("at most 24 cells"), err());
        assertTrue(out().isEmpty(), out());
    }

    @Test
    void malformedTimingIsAUsageError() {
        for (String value : new String[] {"abc", "0", "-2", "31", "9999999999999"}) {
            assertEquals(CommandLineApp.USAGE, app.run("lab", "checkout", "--timing", value), value);
        }
        assertEquals(CommandLineApp.USAGE, app.run("lab", "checkout", "--timing"));
        assertEquals(CommandLineApp.USAGE, app.run("benchmark", "max-size", "2147483647"));
        assertTrue(out().isEmpty(), out());
    }

    @Test
    void infeasibleBenchmarkLabelsThePartialMinimum() {
        assertEquals(CommandLineApp.OK, app.run("benchmark", "infeasible", "1"));
        assertTrue(out().contains("INFEASIBLE for the declared universe"), out());
        assertTrue(out().contains("minimum for coverable subset only"), out());
    }

    @Test
    void researchReproducesTheSmallestCase() {
        assertEquals(CommandLineApp.OK, app.run("research", "3", "3"));
        assertTrue(out().contains("greedy > exact on 0"), out());
    }

    @Test
    void benchmarkPrintsMedians() {
        assertEquals(CommandLineApp.OK, app.run("benchmark", "greedy-counterexample", "3"));
        assertTrue(out().contains("exact (pruned)  median"));
    }

    @Test
    void boundsReportsNodesPrunedAndMillisecondTimes() {
        assertEquals(CommandLineApp.OK, app.run("bounds", "1"));
        String text = out();
        assertTrue(text.contains("median of 1 passes"), text);
        assertTrue(text.contains("4x4 feasible matrices"), text);
        assertTrue(text.contains("50625 instances"), text);
        assertTrue(text.contains(" pruned") && text.contains(" ms"), text);
        assertFalse(text.contains("µs"), text);
    }

    @Test
    void boundsRejectsABadRunCount() {
        assertEquals(CommandLineApp.USAGE, app.run("bounds", "0"));
        assertTrue(err().contains("runs must be between 1 and 100."), err());
    }
}
