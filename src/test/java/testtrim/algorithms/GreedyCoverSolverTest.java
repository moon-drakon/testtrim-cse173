package testtrim.algorithms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;
import testtrim.Datasets;
import testtrim.io.SampleDatasets;
import testtrim.model.CoverageModel;

class GreedyCoverSolverTest {

    private final GreedyCoverSolver solver = new GreedyCoverSolver();

    @Test
    void recordsEachStepOfTheCounterexample() {
        GreedyCoverSolver.Result result = solver.solve(Datasets.counterexample());
        List<GreedyCoverSolver.Step> steps = result.steps();

        assertEquals(3, steps.size());
        assertEquals("T1", steps.get(0).testId());
        assertEquals(List.of("R1", "R2", "R3", "R6", "R7", "R8"), steps.get(0).newlyCovered());
        assertEquals(4, steps.get(0).uncoveredAfter());
        assertEquals("T2", steps.get(1).testId());
        assertEquals(List.of("R4", "R5", "R9"), steps.get(1).newlyCovered());
        assertEquals("T4", steps.get(2).testId());
        assertEquals(List.of("R10"), steps.get(2).newlyCovered());
        assertEquals(0, steps.get(2).uncoveredAfter());
        assertTrue(steps.stream().allMatch(step -> step.tiedWith().isEmpty()),
                "no ties, so the result does not depend on the tie rule");
    }

    @Test
    void tieGoesToTheNaturallySmallerId() throws Exception {
        GreedyCoverSolver.Result result = solver.solve(SampleDatasets.load("tie-break.csv"));
        assertEquals(List.of("T2"), result.selectedIds());
        assertEquals(List.of("T10"), result.steps().get(0).tiedWith());
    }

    @Test
    void tiesCanLeadToARedundantSuite() throws Exception {
        CoverageModel model = SampleDatasets.load("greedy-redundant.csv");
        GreedyCoverSolver.Result result = solver.solve(model);
        assertEquals(List.of("T1", "T2", "T3"), result.selectedIds());
        assertFalse(CoverAnalysis.isInclusionMinimal(model, result.selectedIndices()));
        assertEquals(2, new ExactSetCoverSolver().solve(model).size());
    }

    @Test
    void infeasibleDatasetStillCoversEverythingCoverable() throws Exception {
        GreedyCoverSolver.Result result = solver.solve(SampleDatasets.load("infeasible.csv"));
        assertFalse(result.feasible());
        assertEquals(List.of("R11"), result.uncoverable());
        assertEquals(10, Long.bitCount(result.coveredMask()));
    }

    @Test
    void invariantsHoldOnRandomInstances() {
        Random random = new Random(2026);
        for (int round = 0; round < 2_000; round++) {
            int tests = 1 + random.nextInt(CoverageModel.MAX_TESTS);
            int requirements = 1 + random.nextInt(12);
            int bits = tests * requirements;
            if (bits > 63) {
                continue;
            }
            long code = random.nextLong() & ((1L << bits) - 1);
            CoverageModel model = Datasets.fromCode(code, requirements, tests);
            GreedyCoverSolver.Result result = solver.solve(model);

            long target = model.coverableMask();
            assertEquals(target, result.coveredMask());
            assertEquals(Long.bitCount(target), result.steps().stream().mapToInt(GreedyCoverSolver.Step::gain).sum());
            Set<Integer> distinct = new HashSet<>(result.selectedIndices());
            assertEquals(result.size(), distinct.size(), "a test is never picked twice");
            int previousGain = Integer.MAX_VALUE;
            for (GreedyCoverSolver.Step step : result.steps()) {
                assertTrue(step.gain() > 0, "every pick adds something");
                assertTrue(step.gain() <= previousGain, "gains never increase");
                previousGain = step.gain();
            }
            assertTrue(result.size() <= Math.min(tests, requirements));
        }
    }
}
