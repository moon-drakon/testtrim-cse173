package testtrim.algorithms;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import testtrim.model.CoverageModel;
import testtrim.model.DatasetException;

/**
 * Runs greedy and exact search on every Boolean coverage matrix with m requirements and n tests
 * (2^(m·n) matrices) and counts where greedy needs more tests than the optimum.
 */
public final class ExhaustiveStudy {

    public static final int MAX_CELLS = 24;

    public record Tally(int requirements, int tests, long matrices, long feasible, long greedyWorse,
                        long greedyWorseWithoutTie, long greedyNotInclusionMinimal, int worstGap,
                        String firstCounterexample) {
    }

    private ExhaustiveStudy() {
    }

    public static Tally run(int requirements, int tests) {
        int cells = validateDimensions(requirements, tests);
        GreedyCoverSolver greedy = new GreedyCoverSolver();
        ExactSetCoverSolver exact = new ExactSetCoverSolver();
        long matrices = 1L << cells;
        long feasible = 0;
        long worse = 0;
        long worseWithoutTie = 0;
        long notMinimal = 0;
        int worstGap = 0;
        String first = null;
        for (long code = 0; code < matrices; code++) {
            if (Thread.currentThread().isInterrupted()) {
                throw new java.util.concurrent.CancellationException("Matrix study cancelled");
            }
            CoverageModel model = buildMatrix(code, requirements, tests);
            if (!model.uncoverableRequirements().isEmpty()) {
                continue;
            }
            feasible++;
            GreedyCoverSolver.Result g = greedy.solve(model);
            ExactSetCoverSolver.Result e = exact.solve(model);
            int gap = g.size() - e.size();
            if (gap > 0) {
                worse++;
                worstGap = Math.max(worstGap, gap);
                if (g.steps().stream().allMatch(step -> step.tiedWith().isEmpty())) {
                    worseWithoutTie++;
                }
                if (first == null) {
                    first = describe(model);
                }
            }
            if (!CoverAnalysis.isInclusionMinimal(model, g.selectedIndices())) {
                notMinimal++;
            }
        }
        return new Tally(requirements, tests, matrices, feasible, worse, worseWithoutTie, notMinimal, worstGap, first);
    }

    public static int validateDimensions(int requirements, int tests) {
        long cells = (long) requirements * tests;
        if (requirements < 1 || requirements > CoverageModel.MAX_REQUIREMENTS
                || tests < 1 || tests > CoverageModel.MAX_TESTS || cells > MAX_CELLS) {
            throw new IllegalArgumentException("research needs 1-" + CoverageModel.MAX_REQUIREMENTS
                    + " requirements, 1-" + CoverageModel.MAX_TESTS + " tests, and at most " + MAX_CELLS + " cells.");
        }
        return (int) cells;
    }

    public static CoverageModel matrix(long code, int requirements, int tests) {
        validateDimensions(requirements, tests);
        return buildMatrix(code, requirements, tests);
    }

    private static CoverageModel buildMatrix(long code, int requirements, int tests) {
        List<String> universe = new ArrayList<>();
        for (int j = 1; j <= requirements; j++) {
            universe.add("R" + j);
        }
        Map<String, List<String>> relation = new LinkedHashMap<>();
        for (int i = 0; i < tests; i++) {
            List<String> covered = new ArrayList<>();
            for (int j = 0; j < requirements; j++) {
                if ((code >>> (i * requirements + j) & 1L) != 0) {
                    covered.add(universe.get(j));
                }
            }
            relation.put("T" + (i + 1), covered);
        }
        try {
            return CoverageModel.of("matrix-" + code, universe, relation);
        } catch (DatasetException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String describe(CoverageModel model) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < model.testCount(); i++) {
            if (i > 0) {
                text.append("  ");
            }
            text.append(model.testId(i)).append('=').append(model.coverageOf(i));
        }
        return text.toString();
    }
}
