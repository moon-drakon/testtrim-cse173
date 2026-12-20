package testtrim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import testtrim.algorithms.CoverAnalysis;
import testtrim.algorithms.ExactSetCoverSolver;
import testtrim.algorithms.GreedyCoverSolver;
import testtrim.model.CoverageModel;
import testtrim.verification.CoverageVerifier;

class AcceptanceTest {

    private final GreedyCoverSolver greedy = new GreedyCoverSolver();
    private final ExactSetCoverSolver exact = new ExactSetCoverSolver();
    private final CoverageVerifier verifier = new CoverageVerifier();

    @Test
    @DisplayName("A1: greedy keeps 3 tests, exact finds 2, both cover 10/10")
    void greedyCounterexample() {
        CoverageModel model = Datasets.counterexample();

        GreedyCoverSolver.Result g = greedy.solve(model);
        ExactSetCoverSolver.Result e = exact.solve(model);

        assertEquals(List.of("T1", "T2", "T4"), g.selectedIds());
        assertEquals(List.of(6, 3, 1), g.steps().stream().map(GreedyCoverSolver.Step::gain).toList());
        assertEquals(List.of("T3", "T4"), e.selectedIds());
        assertEquals(3, g.size());
        assertEquals(2, e.size());

        CoverageVerifier.Report greedyReport = verifier.verify(model, g.selectedIds());
        CoverageVerifier.Report exactReport = verifier.verify(model, e.selectedIds());
        assertTrue(greedyReport.valid());
        assertTrue(exactReport.valid());
        assertEquals("10/10", greedyReport.coverageText());
        assertEquals("10/10", exactReport.coverageText());

        assertTrue(CoverAnalysis.isInclusionMinimal(model, g.selectedIndices()),
                "greedy suite is inclusion-minimal yet not minimum");
    }

    @Test
    @DisplayName("A2: empty universe has exact optimum 0")
    void emptyUniverse() {
        CoverageModel model = Datasets.parse("requirements\nT1\nT2\n");

        ExactSetCoverSolver.Result e = exact.solve(model);
        GreedyCoverSolver.Result g = greedy.solve(model);

        assertTrue(e.feasible());
        assertEquals(0, e.size());
        assertEquals(0, g.size());
        assertTrue(verifier.verify(model, e.selectedIds()).valid());
    }

    @Test
    @DisplayName("A3: an uncoverable R11 makes the dataset infeasible with R11 as witness")
    void uncoverableRequirement() {
        CoverageModel model = Datasets.parse(Datasets.COUNTEREXAMPLE.replaceFirst("R10\n", "R10,R11\n"));

        ExactSetCoverSolver.Result e = exact.solve(model);
        GreedyCoverSolver.Result g = greedy.solve(model);

        assertFalse(e.feasible());
        assertFalse(g.feasible());
        assertEquals(List.of("R11"), e.uncoverable());
        assertEquals(List.of("R11"), g.uncoverable());
        CoverageVerifier.Report report = verifier.verify(model, e.selectedIds());
        assertFalse(report.valid());
        assertEquals(List.of("R11"), report.missing());
    }

    @Test
    @DisplayName("A4: identical coverage under different IDs returns one test by the tie rule")
    void identicalCoverage() {
        CoverageModel model = Datasets.parse("""
                requirements,R1,R2,R3
                T10,R1,R2,R3
                T2,R1,R2,R3
                """);

        assertEquals(List.of("T2"), exact.solve(model).selectedIds());
        assertEquals(List.of("T2"), greedy.solve(model).selectedIds());
        assertEquals(List.of("T10"), greedy.solve(model).steps().get(0).tiedWith());
    }

    @Test
    @DisplayName("A5: a tampered suite {T3} is rejected with R6..R10 missing")
    void tamperedSolution() {
        CoverageModel model = Datasets.counterexample();

        CoverageVerifier.Report report = verifier.verify(model, List.of("T3"));

        assertFalse(report.valid());
        assertEquals(List.of("R6", "R7", "R8", "R9", "R10"), report.missing());
        assertEquals("5/10", report.coverageText());
    }
}
