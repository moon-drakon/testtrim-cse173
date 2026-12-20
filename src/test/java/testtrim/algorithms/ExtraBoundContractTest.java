package testtrim.algorithms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import testtrim.io.SampleDatasets;
import testtrim.model.CoverageModel;

/** Checks the solver side of the LowerBound contract, so S1 can rely on it. */
class ExtraBoundContractTest {

    private static final class Recording implements LowerBound {
        long calls;
        final List<String> violations = new ArrayList<>();

        @Override
        public String name() {
            return "Recording";
        }

        @Override
        public Bound compute(long[] masks, int from, long target) {
            calls++;
            long union = 0;
            for (int i = from; i < masks.length; i++) {
                union |= masks[i];
            }
            if (from < 0 || from > masks.length || (union & target) != target) {
                violations.add("from " + from + ", target " + Long.toBinaryString(target));
            }
            return new Bound(0, 0L);
        }
    }

    private static List<CoverageModel> models() throws Exception {
        List<CoverageModel> models = new ArrayList<>();
        for (SampleDatasets.Sample sample : SampleDatasets.ALL) {
            models.add(SampleDatasets.load(sample));
        }
        for (CoverageModel model : BoundComparison.feasibleMatrices(3, 4)) {
            models.add(model);
        }
        for (long code = 0; code < 4096; code++) {
            models.add(ExhaustiveStudy.matrix(code, 3, 4));
        }
        return models;
    }

    @Test
    void extraBoundIsOnlyAskedAboutCoverableResiduals() throws Exception {
        Recording recording = new Recording();
        ExactSetCoverSolver solver = new ExactSetCoverSolver(ExactSetCoverSolver.Strategy.PRUNED, recording);
        for (CoverageModel model : models()) {
            solver.solve(model);
        }
        assertTrue(recording.calls > 0);
        assertEquals(List.of(), recording.violations);
    }

    @Test
    void aZeroExtraBoundChangesNothing() throws Exception {
        ExactSetCoverSolver baseline = new ExactSetCoverSolver(ExactSetCoverSolver.Strategy.PRUNED);
        ExactSetCoverSolver withZero = new ExactSetCoverSolver(ExactSetCoverSolver.Strategy.PRUNED, new Recording());
        for (CoverageModel model : models()) {
            ExactSetCoverSolver.Result a = baseline.solve(model);
            ExactSetCoverSolver.Result b = withZero.solve(model);
            assertEquals(a.selectedIndices(), b.selectedIndices(), model.name());
            assertEquals(a.totalWork(), b.totalWork(), model.name());
            assertEquals(a.totalPruned(), b.totalPruned(), model.name());
        }
    }
}
