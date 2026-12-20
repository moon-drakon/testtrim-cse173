package testtrim.algorithms;

import java.util.ArrayList;
import java.util.List;
import testtrim.model.CoverageModel;

/**
 * Exact minimum Set Cover by subset search in increasing cardinality.
 *
 * <p>For k = 0, 1, 2, ... the k-subsets of T are visited in lexicographic order of their
 * index tuples, and the first subset whose union equals the target is returned. Every
 * subset of size below k has already been ruled out, so no smaller cover exists, and among
 * the minimum covers the returned one is the lexicographically first. That is the tie rule.
 *
 * <p>{@link Strategy#PLAIN} evaluates every k-subset. {@link Strategy#PRUNED} walks the same
 * order depth-first but skips a branch when no completion of it can cover the target, and
 * starts at the counting bound k ≥ ⌈|U| / max|C(t)|⌉. Both return the same subset.
 */
public final class ExactSetCoverSolver {

    public enum Strategy { PLAIN, PRUNED }

    /** Search effort at one cardinality. {@code work} counts complete subsets (PLAIN) or search nodes (PRUNED). */
    public record Level(int k, long combinations, long work, long pruned, boolean skippedByBound, boolean found) {
    }

    public record Result(CoverageModel model, boolean feasible, List<Integer> selectedIndices,
                         List<String> uncoverable, long elapsedNanos, Strategy strategy,
                         int lowerBound, List<Level> levels) implements CoverSolution {

        @Override
        public String algorithmName() {
            return "Exact";
        }

        public long totalWork() {
            return levels.stream().mapToLong(Level::work).sum();
        }

        public long totalPruned() {
            return levels.stream().mapToLong(Level::pruned).sum();
        }
    }

    private final Strategy strategy;
    private final LowerBound extraBound;

    public ExactSetCoverSolver() {
        this(Strategy.PRUNED);
    }

    public ExactSetCoverSolver(Strategy strategy) {
        this(strategy, null);
    }

    /**
     * PRUNED search that also uses {@code extraBound}: at the root it raises the starting level
     * to max(counting bound, extra bound), and at every node it cuts the branch when the extra
     * bound for the still-missing requirements exceeds the remaining slots.
     */
    public ExactSetCoverSolver(Strategy strategy, LowerBound extraBound) {
        if (extraBound != null && strategy != Strategy.PRUNED) {
            throw new IllegalArgumentException("An extra bound needs the PRUNED strategy");
        }
        this.strategy = strategy;
        this.extraBound = extraBound;
    }

    public Result solve(CoverageModel model) {
        long start = System.nanoTime();
        long[] masks = model.masks();
        int n = masks.length;
        long target = model.universeMask() & model.coverableMask();
        int lowerBound = countingLowerBound(masks, target);
        if (extraBound != null) {
            lowerBound = Math.max(lowerBound, extraBound.compute(masks, 0, target).value());
        }

        Search search = new Search(masks, target, extraBound);
        List<Level> levels = new ArrayList<>();
        int[] chosen = null;
        for (int k = 0; k <= n && chosen == null; k++) {
            long combinations = binomial(n, k);
            if (strategy == Strategy.PRUNED && k < lowerBound) {
                levels.add(new Level(k, combinations, 0, 0, true, false));
                continue;
            }
            search.reset(k);
            chosen = strategy == Strategy.PLAIN ? search.plain() : search.pruned();
            levels.add(new Level(k, combinations, search.work, search.pruned, false, chosen != null));
        }
        if (chosen == null) {
            throw new IllegalStateException("The coverable target must always have a cover");
        }
        List<Integer> selected = new ArrayList<>(chosen.length);
        for (int index : chosen) {
            selected.add(index);
        }
        long elapsed = System.nanoTime() - start;
        List<String> uncoverable = model.uncoverableRequirements();
        return new Result(model, uncoverable.isEmpty(), List.copyOf(selected), uncoverable, elapsed,
                strategy, lowerBound, List.copyOf(levels));
    }

    /** No k tests can cover |target| requirements if k · max|C(t)| < |target|. */
    static int countingLowerBound(long[] masks, long target) {
        int remaining = Long.bitCount(target);
        if (remaining == 0) {
            return 0;
        }
        int largest = 0;
        for (long mask : masks) {
            largest = Math.max(largest, Long.bitCount(mask & target));
        }
        return (remaining + largest - 1) / largest;
    }

    public static long binomial(int n, int k) {
        if (k < 0 || k > n) {
            return 0;
        }
        long result = 1;
        for (int i = 1; i <= k; i++) {
            result = result * (n - k + i) / i;
        }
        return result;
    }

    private static final class Search {
        private final long[] masks;
        private final long target;
        private final long[] suffixUnion;
        private final int[] suffixLargest;
        private final LowerBound extra;
        private int k;
        private int[] picked;
        private long work;
        private long pruned;

        Search(long[] masks, long target, LowerBound extra) {
            this.masks = masks;
            this.target = target;
            this.extra = extra;
            int n = masks.length;
            suffixUnion = new long[n + 1];
            suffixLargest = new int[n + 1];
            for (int i = n - 1; i >= 0; i--) {
                suffixUnion[i] = suffixUnion[i + 1] | masks[i];
                suffixLargest[i] = Math.max(suffixLargest[i + 1], Long.bitCount(masks[i] & target));
            }
        }

        void reset(int size) {
            k = size;
            picked = new int[size];
            work = 0;
            pruned = 0;
        }

        int[] plain() {
            int n = masks.length;
            int[] idx = new int[k];
            for (int i = 0; i < k; i++) {
                idx[i] = i;
            }
            long[] prefix = new long[k + 1];
            int from = 0;
            while (true) {
                for (int d = from; d < k; d++) {
                    prefix[d + 1] = prefix[d] | masks[idx[d]];
                }
                work++;
                if ((prefix[k] & target) == target) {
                    return idx;
                }
                int i = k - 1;
                while (i >= 0 && idx[i] == n - k + i) {
                    i--;
                }
                if (i < 0) {
                    return null;
                }
                idx[i]++;
                for (int j = i + 1; j < k; j++) {
                    idx[j] = idx[j - 1] + 1;
                }
                from = i;
            }
        }

        int[] pruned() {
            if (k == 0) {
                work++;
                return target == 0 ? picked : null;
            }
            return extend(0, 0, 0L) ? picked : null;
        }

        private boolean extend(int depth, int from, long covered) {
            int n = masks.length;
            int slotsAfter = k - depth - 1;
            for (int i = from; i <= n - k + depth; i++) {
                work++;
                long next = covered | masks[i];
                int missing = Long.bitCount(target & ~next);
                if (missing == 0) {
                    if (slotsAfter == 0) {
                        picked[depth] = i;
                        return true;
                    }
                } else if (slotsAfter == 0
                        || ((next | suffixUnion[i + 1]) & target) != target
                        || missing > slotsAfter * suffixLargest[i + 1]
                        || (extra != null && extra.compute(masks, i + 1, target & ~next).value() > slotsAfter)) {
                    pruned++;
                    continue;
                }
                picked[depth] = i;
                if (extend(depth + 1, i + 1, next)) {
                    return true;
                }
            }
            return false;
        }
    }
}
