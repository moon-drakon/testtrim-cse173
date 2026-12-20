package testtrim.algorithms;

import java.util.ArrayList;
import java.util.List;
import testtrim.model.CoverageModel;

/**
 * Greedy Set Cover. Each round picks the test that covers the most still-uncovered
 * requirements; ties go to the test that comes first in natural ID order.
 *
 * <p>Invariant after round k: {@code covered} is the union of the k chosen masks, and
 * every chosen test added at least one new requirement. The loop stops when the coverable
 * part of U is covered, so it runs at most min(|T|, |U|) rounds.
 */
public final class GreedyCoverSolver {

    public record Step(int number, int testIndex, String testId, int gain,
                       List<String> newlyCovered, List<String> tiedWith, int uncoveredAfter) {
    }

    public record Result(CoverageModel model, boolean feasible, List<Integer> selectedIndices,
                         List<Step> steps, List<String> uncoverable, long elapsedNanos) implements CoverSolution {

        @Override
        public String algorithmName() {
            return "Greedy";
        }
    }

    public Result solve(CoverageModel model) {
        long start = System.nanoTime();
        long target = model.universeMask() & model.coverableMask();
        int n = model.testCount();

        long covered = 0L;
        List<Integer> selected = new ArrayList<>();
        List<Step> steps = new ArrayList<>();
        while (covered != target) {
            int best = -1;
            int bestGain = 0;
            for (int i = 0; i < n; i++) {
                int gain = Long.bitCount(model.mask(i) & ~covered);
                if (gain > bestGain) {
                    best = i;
                    bestGain = gain;
                }
            }
            List<String> tied = new ArrayList<>();
            for (int i = best + 1; i < n; i++) {
                if (Long.bitCount(model.mask(i) & ~covered) == bestGain) {
                    tied.add(model.testId(i));
                }
            }
            long gained = model.mask(best) & ~covered;
            covered |= gained;
            selected.add(best);
            steps.add(new Step(steps.size() + 1, best, model.testId(best), bestGain,
                    model.requirementsIn(gained), List.copyOf(tied), Long.bitCount(target & ~covered)));
        }
        long elapsed = System.nanoTime() - start;
        List<String> uncoverable = model.uncoverableRequirements();
        return new Result(model, uncoverable.isEmpty(), List.copyOf(selected), List.copyOf(steps),
                uncoverable, elapsed);
    }
}
