package testtrim.verification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import testtrim.Datasets;
import testtrim.algorithms.CoverAnalysis;
import testtrim.algorithms.ExactSetCoverSolver;
import testtrim.algorithms.GreedyCoverSolver;
import testtrim.model.CoverageModel;

/**
 * Enumerates every Boolean coverage matrix of a given shape and checks the solvers against
 * the BFS oracle and the independent verifier. Counts are printed so TESTING.md can quote
 * the observed numbers.
 */
class ExhaustiveValidationTest {

    private final GreedyCoverSolver greedy = new GreedyCoverSolver();
    private final ExactSetCoverSolver exact = new ExactSetCoverSolver(ExactSetCoverSolver.Strategy.PRUNED);
    private final ExactSetCoverSolver plain = new ExactSetCoverSolver(ExactSetCoverSolver.Strategy.PLAIN);
    private final CoverageVerifier verifier = new CoverageVerifier();

    record Tally(long matrices, long feasible, long greedyWorse, long greedyWorseWithoutTie, long greedyRedundant) {
    }

    private Tally enumerate(int requirements, int tests, boolean checkPlain) {
        long matrices = 1L << (requirements * tests);
        long feasible = 0;
        long worse = 0;
        long worseWithoutTie = 0;
        long redundant = 0;
        for (long code = 0; code < matrices; code++) {
            CoverageModel model = Datasets.fromCode(code, requirements, tests);
            ExactSetCoverSolver.Result e = exact.solve(model);
            GreedyCoverSolver.Result g = greedy.solve(model);

            int oracle = BfsOracle.minimumCoverSize(model.requirementIds(), model.coverageRelation());
            assertEquals(oracle, e.size(), () -> "exact vs BFS on matrix " + model.name());
            if (checkPlain) {
                assertEquals(e.selectedIds(), plain.solve(model).selectedIds(), model.name());
            }

            CoverageVerifier.Report exactReport = verifier.verify(model, e.selectedIds());
            CoverageVerifier.Report greedyReport = verifier.verify(model, g.selectedIds());
            assertEquals(e.feasible(), exactReport.valid(), model.name());
            assertEquals(g.feasible(), greedyReport.valid(), model.name());
            assertEquals(exactReport.coveredCount(), greedyReport.coveredCount(), model.name());
            assertTrue(g.size() >= e.size(), model.name());

            if (e.feasible()) {
                feasible++;
                if (g.size() > e.size()) {
                    worse++;
                    boolean tie = g.steps().stream().anyMatch(step -> !step.tiedWith().isEmpty());
                    if (!tie) {
                        worseWithoutTie++;
                    }
                }
                if (!CoverAnalysis.isInclusionMinimal(model, g.selectedIndices())) {
                    redundant++;
                }
            }
        }
        Tally tally = new Tally(matrices, feasible, worse, worseWithoutTie, redundant);
        System.out.printf("[exhaustive] |U|=%d |T|=%d matrices=%d feasible=%d greedy>exact=%d "
                        + "(without any tie: %d) greedy-not-inclusion-minimal=%d%n",
                requirements, tests, tally.matrices(), tally.feasible(), tally.greedyWorse(),
                tally.greedyWorseWithoutTie(), tally.greedyRedundant());
        return tally;
    }

    @Test
    @DisplayName("All 4,096 matrices with 3 requirements and 4 tests agree with the BFS oracle")
    void threeRequirementsFourTests() {
        Tally tally = enumerate(3, 4, true);
        assertEquals(4_096, tally.matrices());
        assertEquals(15L * 15 * 15, tally.feasible(), "each requirement needs a non-empty column: (2^4 - 1)^3");
        assertEquals(0, tally.greedyWorse(), "with |U| <= 3 greedy is provably optimal");
    }

    @Test
    @DisplayName("All 32,768 matrices with 3 requirements and 5 tests: greedy is never worse")
    void threeRequirementsFiveTests() {
        Tally tally = enumerate(3, 5, false);
        assertEquals(31L * 31 * 31, tally.feasible());
        assertEquals(0, tally.greedyWorse());
    }

    @Test
    @DisplayName("All 65,536 matrices with 4 requirements and 4 tests: greedy loses only after a tie")
    void fourRequirementsFourTests() {
        Tally tally = enumerate(4, 4, true);
        assertEquals(15L * 15 * 15 * 15, tally.feasible());
        assertTrue(tally.greedyWorse() > 0, "4 requirements are enough for greedy to lose");
        assertEquals(0, tally.greedyWorseWithoutTie());
    }
}
