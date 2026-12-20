package testtrim.algorithms;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import testtrim.model.CoverageModel;

/**
 * Compares the baseline pruned search with the same search using an extra lower bound. Both
 * runs must return the same subset. Search work is counted in nodes, the same unit for both.
 */
public final class BoundComparison {

    public record Row(String dataset, int minimum, int baselineBound, int enhancedBound,
                      long baselineNodes, long enhancedNodes, long baselinePruned, long enhancedPruned,
                      long baselineNanos, long enhancedNanos, boolean sameSubset) {
    }

    public record Summary(String boundName, List<Row> rows, String unavailable) {

        public boolean available() {
            return unavailable == null;
        }

        public long instances() {
            return rows.size();
        }

        public long sameSubset() {
            return rows.stream().filter(Row::sameSubset).count();
        }

        public long baselineNodes() {
            return rows.stream().mapToLong(Row::baselineNodes).sum();
        }

        public long enhancedNodes() {
            return rows.stream().mapToLong(Row::enhancedNodes).sum();
        }

        public long tighterRootBound() {
            return rows.stream().filter(r -> r.enhancedBound() > r.baselineBound()).count();
        }

        public long fewerNodes() {
            return rows.stream().filter(r -> r.enhancedNodes() < r.baselineNodes()).count();
        }

        public long moreNodes() {
            return rows.stream().filter(r -> r.enhancedNodes() > r.baselineNodes()).count();
        }

        public long baselinePruned() {
            return rows.stream().mapToLong(Row::baselinePruned).sum();
        }

        public long enhancedPruned() {
            return rows.stream().mapToLong(Row::enhancedPruned).sum();
        }
    }

    /** Baseline search effort alone, for when the extra bound is not available. */
    public record Baseline(long instances, long nodes, long pruned) {
    }

    /**
     * Median wall time of one pass that solves every model, after one warm-up pass of each solver.
     * Passes alternate their order. {@code enhancedNanos} is -1 when the extra bound is not available.
     */
    public record Timing(int runs, long baselineNanos, long enhancedNanos) {
    }

    private BoundComparison() {
    }

    public static Summary compare(Iterable<CoverageModel> models, LowerBound bound) {
        List<Row> rows = new ArrayList<>();
        ExactSetCoverSolver baseline = new ExactSetCoverSolver(ExactSetCoverSolver.Strategy.PRUNED);
        ExactSetCoverSolver enhanced = new ExactSetCoverSolver(ExactSetCoverSolver.Strategy.PRUNED, bound);
        try {
            for (CoverageModel model : models) {
                checkCancelled();
                ExactSetCoverSolver.Result a = baseline.solve(model);
                ExactSetCoverSolver.Result b = enhanced.solve(model);
                rows.add(new Row(model.name(), a.size(), a.lowerBound(), b.lowerBound(), a.totalWork(), b.totalWork(),
                        a.totalPruned(), b.totalPruned(), a.elapsedNanos(), b.elapsedNanos(),
                        a.selectedIndices().equals(b.selectedIndices())));
            }
        } catch (UnsupportedOperationException e) {
            return new Summary(bound.name(), List.copyOf(rows), e.getMessage());
        }
        return new Summary(bound.name(), List.copyOf(rows), null);
    }

    public static Baseline baseline(Iterable<CoverageModel> models) {
        ExactSetCoverSolver solver = new ExactSetCoverSolver(ExactSetCoverSolver.Strategy.PRUNED);
        long instances = 0;
        long nodes = 0;
        long pruned = 0;
        for (CoverageModel model : models) {
            checkCancelled();
            ExactSetCoverSolver.Result result = solver.solve(model);
            instances++;
            nodes += result.totalWork();
            pruned += result.totalPruned();
        }
        return new Baseline(instances, nodes, pruned);
    }

    public static Timing time(List<CoverageModel> models, LowerBound bound, int runs) {
        if (runs < 1) {
            throw new IllegalArgumentException("runs must be at least 1");
        }
        ExactSetCoverSolver baseline = new ExactSetCoverSolver(ExactSetCoverSolver.Strategy.PRUNED);
        ExactSetCoverSolver enhanced = new ExactSetCoverSolver(ExactSetCoverSolver.Strategy.PRUNED, bound);
        boolean available = true;
        pass(models, baseline);
        try {
            pass(models, enhanced);
        } catch (UnsupportedOperationException e) {
            available = false;
        }
        long[] a = new long[runs];
        long[] b = new long[runs];
        for (int r = 0; r < runs; r++) {
            if (available && r % 2 == 1) {
                b[r] = pass(models, enhanced);
                a[r] = pass(models, baseline);
            } else {
                a[r] = pass(models, baseline);
                b[r] = available ? pass(models, enhanced) : -1;
            }
        }
        return new Timing(runs, median(a), available ? median(b) : -1);
    }

    private static long pass(List<CoverageModel> models, ExactSetCoverSolver solver) {
        long start = System.nanoTime();
        for (CoverageModel model : models) {
            checkCancelled();
            solver.solve(model);
        }
        return System.nanoTime() - start;
    }

    private static void checkCancelled() {
        if (Thread.currentThread().isInterrupted()) {
            throw new java.util.concurrent.CancellationException("Bound comparison cancelled");
        }
    }

    private static long median(long[] values) {
        long[] sorted = values.clone();
        Arrays.sort(sorted);
        return sorted[sorted.length / 2];
    }

    /** Every feasible matrix with {@code requirements} columns and {@code tests} rows, generated lazily. */
    public static Iterable<CoverageModel> feasibleMatrices(int requirements, int tests) {
        long count = 1L << ExhaustiveStudy.validateDimensions(requirements, tests);
        return () -> new Iterator<>() {
            private long code = advance(0);

            private long advance(long from) {
                for (long c = from; c < count; c++) {
                    CoverageModel model = ExhaustiveStudy.matrix(c, requirements, tests);
                    if ((model.coverableMask() & model.universeMask()) == model.universeMask()) {
                        return c;
                    }
                }
                return count;
            }

            @Override
            public boolean hasNext() {
                return code < count;
            }

            @Override
            public CoverageModel next() {
                if (!hasNext()) {
                    throw new NoSuchElementException();
                }
                CoverageModel model = ExhaustiveStudy.matrix(code, requirements, tests);
                code = advance(code + 1);
                return model;
            }
        };
    }
}
