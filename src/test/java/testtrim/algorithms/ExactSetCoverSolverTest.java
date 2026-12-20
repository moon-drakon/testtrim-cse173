package testtrim.algorithms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import testtrim.Datasets;
import testtrim.io.SampleDatasets;
import testtrim.model.CoverageModel;

class ExactSetCoverSolverTest {

    private final ExactSetCoverSolver plain = new ExactSetCoverSolver(ExactSetCoverSolver.Strategy.PLAIN);
    private final ExactSetCoverSolver pruned = new ExactSetCoverSolver(ExactSetCoverSolver.Strategy.PRUNED);

    @Test
    void plainSearchRulesOutEverySmallerSubset() {
        ExactSetCoverSolver.Result result = plain.solve(Datasets.counterexample());

        assertEquals(List.of("T3", "T4"), result.selectedIds());
        List<ExactSetCoverSolver.Level> levels = result.levels();
        assertEquals(3, levels.size());
        assertEquals(1, levels.get(0).work());
        assertEquals(4, levels.get(1).work());
        assertFalse(levels.get(0).found());
        assertFalse(levels.get(1).found());
        assertEquals(6, levels.get(2).work(), "{T3,T4} is the last of the six 2-subsets");
        assertTrue(levels.get(2).found());
    }

    @Test
    void prunedSearchStartsAtTheCountingBound() {
        ExactSetCoverSolver.Result result = pruned.solve(Datasets.counterexample());

        assertEquals(List.of("T3", "T4"), result.selectedIds());
        assertEquals(2, result.lowerBound(), "ceil(10 / 6) = 2");
        assertTrue(result.levels().get(0).skippedByBound());
        assertTrue(result.levels().get(1).skippedByBound());
    }

    @Test
    void countingBoundIsSound() {
        assertEquals(0, ExactSetCoverSolver.countingLowerBound(new long[] {0b1}, 0L));
        assertEquals(2, ExactSetCoverSolver.countingLowerBound(new long[] {0b0111, 0b1000}, 0b1111));
        assertEquals(3, ExactSetCoverSolver.countingLowerBound(new long[] {0b11, 0b1100, 0b110000}, 0b111111));
    }

    @Test
    void binomialCoefficients() {
        assertEquals(1, ExactSetCoverSolver.binomial(18, 0));
        assertEquals(48_620, ExactSetCoverSolver.binomial(18, 9));
        assertEquals(0, ExactSetCoverSolver.binomial(4, 5));
        long sum = 0;
        for (int k = 0; k <= 18; k++) {
            sum += ExactSetCoverSolver.binomial(18, k);
        }
        assertEquals(1L << 18, sum, "sum over k of C(n, k) = 2^n");
    }

    @Test
    void tieRuleReturnsTheLexicographicallyFirstMinimumCover() {
        CoverageModel model = Datasets.parse("""
                requirements,A,B,C,D
                T1,A,B
                T2,C,D
                T3,A,C
                T4,B,D
                """);
        assertEquals(List.of("T1", "T2"), plain.solve(model).selectedIds());
        assertEquals(List.of("T1", "T2"), pruned.solve(model).selectedIds());
        assertEquals(2, CoverAnalysis.powerSet(model).minimumCovers(), "{T1,T2} and {T3,T4} are both minimum");
    }

    @Test
    void handlesTheMaximumSupportedInput() throws Exception {
        CoverageModel model = SampleDatasets.load("max-size.csv");
        ExactSetCoverSolver.Result fast = pruned.solve(model);
        ExactSetCoverSolver.Result slow = plain.solve(model);

        assertTrue(fast.feasible());
        assertEquals(slow.selectedIds(), fast.selectedIds());
        assertTrue(fast.size() <= new GreedyCoverSolver().solve(model).size());
        assertTrue(fast.totalWork() < slow.totalWork(), "pruning visits fewer nodes than plain enumeration");
    }

    @Test
    void infeasibleDatasetReportsWitnessAndMinimumForCoverablePart() throws Exception {
        ExactSetCoverSolver.Result result = pruned.solve(SampleDatasets.load("infeasible.csv"));
        assertFalse(result.feasible());
        assertEquals(List.of("R11"), result.uncoverable());
        assertEquals(List.of("T3", "T4"), result.selectedIds());
    }

    @Test
    void noTestsAndNoRequirements() {
        CoverageModel model = Datasets.parse("requirements\n");
        ExactSetCoverSolver.Result result = pruned.solve(model);
        assertTrue(result.feasible());
        assertEquals(0, result.size());
    }

    @Test
    void noTestsButSomeRequirementsIsInfeasible() {
        CoverageModel model = Datasets.parse("requirements,R1\n");
        ExactSetCoverSolver.Result result = pruned.solve(model);
        assertFalse(result.feasible());
        assertEquals(List.of("R1"), result.uncoverable());
        assertEquals(0, result.size());
    }

    @Test
    void plainAndPrunedAgreeWithGreedyBoundOnRandomInstances() {
        Random random = new Random(173);
        GreedyCoverSolver greedy = new GreedyCoverSolver();
        for (int round = 0; round < 500; round++) {
            int tests = 1 + random.nextInt(14);
            int requirements = 1 + random.nextInt(4);
            CoverageModel model = Datasets.fromCode(random.nextLong() & ((1L << (tests * requirements)) - 1),
                    requirements, tests);
            ExactSetCoverSolver.Result a = plain.solve(model);
            ExactSetCoverSolver.Result b = pruned.solve(model);
            assertEquals(a.selectedIds(), b.selectedIds());
            assertEquals(model.coverableMask(), a.coveredMask());
            assertTrue(a.size() <= greedy.solve(model).size());
        }
    }
}
