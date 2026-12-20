package testtrim.ui;

import java.util.List;
import testtrim.algorithms.CoverAnalysis;
import testtrim.algorithms.ExactSetCoverSolver;
import testtrim.algorithms.GreedyCoverSolver;
import testtrim.model.CoverageModel;
import testtrim.verification.CoverageVerifier;

/** Everything the pages display for one dataset, computed once per change. */
record Analysis(CoverageModel model,
                GreedyCoverSolver.Result greedy,
                ExactSetCoverSolver.Result exact,
                ExactSetCoverSolver.Result plain,
                CoverageVerifier.Report greedyReport,
                CoverageVerifier.Report exactReport,
                List<CoverAnalysis.Contribution> greedyContributions,
                List<CoverAnalysis.Contribution> exactContributions,
                List<String> necessaryTests,
                CoverAnalysis.PowerSetSummary powerSet,
                long greedyNanos,
                long exactNanos,
                long plainNanos,
                long computeNanos) {

    static final int TIMED_RUNS = 5;

    static Analysis of(CoverageModel model) {
        long start = System.nanoTime();
        GreedyCoverSolver greedySolver = new GreedyCoverSolver();
        ExactSetCoverSolver exactSolver = new ExactSetCoverSolver(ExactSetCoverSolver.Strategy.PRUNED);
        ExactSetCoverSolver plainSolver = new ExactSetCoverSolver(ExactSetCoverSolver.Strategy.PLAIN);
        GreedyCoverSolver.Result greedy = greedySolver.solve(model);
        ExactSetCoverSolver.Result exact = exactSolver.solve(model);
        ExactSetCoverSolver.Result plain = plainSolver.solve(model);
        long[] g = new long[TIMED_RUNS];
        long[] e = new long[TIMED_RUNS];
        long[] p = new long[TIMED_RUNS];
        for (int run = 0; run < TIMED_RUNS; run++) {
            g[run] = greedySolver.solve(model).elapsedNanos();
            e[run] = exactSolver.solve(model).elapsedNanos();
            p[run] = plainSolver.solve(model).elapsedNanos();
        }
        CoverageVerifier verifier = new CoverageVerifier();
        return new Analysis(model, greedy, exact, plain,
                verifier.verify(model, greedy.selectedIds()),
                verifier.verify(model, exact.selectedIds()),
                CoverAnalysis.contributions(model, greedy.selectedIndices()),
                CoverAnalysis.contributions(model, exact.selectedIndices()),
                CoverAnalysis.necessaryTests(model),
                CoverAnalysis.powerSet(model),
                median(g), median(e), median(p),
                System.nanoTime() - start);
    }

    private static long median(long[] values) {
        long[] sorted = values.clone();
        java.util.Arrays.sort(sorted);
        return sorted[sorted.length / 2];
    }

    boolean feasible() {
        return exact.feasible();
    }

    boolean greedyInclusionMinimal() {
        return greedyReport.valid() && greedyContributions.stream().noneMatch(CoverAnalysis.Contribution::redundant);
    }

    int gap() {
        return greedy.size() - exact.size();
    }
}
