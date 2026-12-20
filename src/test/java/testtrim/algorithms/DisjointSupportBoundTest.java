package testtrim.algorithms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;
import testtrim.Datasets;
import testtrim.io.SampleDatasets;
import testtrim.model.CoverageModel;
import testtrim.verification.BoundWitnessValidator;
import testtrim.verification.BfsOracle;

/** Acceptance tests for the disjoint-support bound. */
class DisjointSupportBoundTest {

    private final DisjointSupportBound bound = new DisjointSupportBound();
    private final BoundWitnessValidator validator = new BoundWitnessValidator();

    @Test
    void emptyTargetNeedsNoTests() {
        assertEquals(new LowerBound.Bound(0, 0L), bound.compute(Datasets.counterexample().masks(), 0, 0L));
    }

    @Test
    void demoDatasetGivesTwoWithAValidWitness() {
        CoverageModel demo = Datasets.counterexample();
        LowerBound.Bound result = bound.compute(demo.masks(), 0, demo.universeMask());
        assertEquals(2, result.value());
        assertTrue(validator.validate(demo, result).valid(), validator.validate(demo, result).problems().toString());
    }

    @Test
    void beatsTheCountingBoundWhenOneTestIsLarge() throws Exception {
        CoverageModel model = CoverageModel.of("gap", List.of("R1", "R2", "R3", "R4", "R5", "R6", "R7", "R8"), Map.of(
                "T1", List.of("R1", "R2", "R3", "R4", "R5", "R6"),
                "T2", List.of("R7"),
                "T3", List.of("R8"),
                "T4", List.of("R1", "R7")));
        long target = model.universeMask();
        assertEquals(2, new CountingBound().compute(model.masks(), 0, target).value());
        LowerBound.Bound result = bound.compute(model.masks(), 0, target);
        assertEquals(3, result.value());
        assertTrue(validator.validate(model, result).valid());
        assertEquals(3, new ExactSetCoverSolver().solve(model).size());
    }

    @Test
    void neverExceedsTheMinimumOnEveryFeasible4x4Matrix() {
        for (CoverageModel model : BoundComparison.feasibleMatrices(4, 4)) {
            LowerBound.Bound result = bound.compute(model.masks(), 0, model.universeMask());
            int minimum = BfsOracle.minimumCoverSize(model.requirementIds(), model.coverageRelation());
            assertTrue(result.value() <= minimum, model.name());
            assertTrue(validator.validate(model, result).valid(), model.name());
        }
    }

    @Test
    void validForSuffixesAndPartialTargets() {
        Random random = new Random(173);
        BruteForceBound truth = new BruteForceBound();
        for (int run = 0; run < 3000; run++) {
            int n = 1 + random.nextInt(6);
            long[] masks = new long[n];
            for (int i = 0; i < n; i++) {
                masks[i] = random.nextLong() & 0xFFL;
            }
            int from = random.nextInt(n);
            long union = 0;
            for (int i = from; i < n; i++) {
                union |= masks[i];
            }
            long target = union & random.nextLong();
            LowerBound.Bound result = bound.compute(masks, from, target);
            assertTrue(result.value() <= truth.compute(masks, from, target).value(), "run " + run);
            assertEquals(result.value(), Long.bitCount(result.witness()));
            assertEquals(result.witness(), result.witness() & target);
            for (int i = from; i < n; i++) {
                assertTrue(Long.bitCount(masks[i] & result.witness()) <= 1, "run " + run);
            }
        }
    }

    @Test
    void everyThreeByFourResidualStateAgreesWithAnIndependentOracle() {
        BruteForceBound oracle = new BruteForceBound();
        long checked = 0;
        for (int code = 0; code < 4096; code++) {
            long[] masks = {code & 7L, code >>> 3 & 7L, code >>> 6 & 7L, code >>> 9 & 7L};
            long[] original = masks.clone();
            for (int from = 0; from <= masks.length; from++) {
                long suffix = 0;
                for (int i = from; i < masks.length; i++) {
                    suffix |= masks[i];
                }
                for (long target = suffix;; target = (target - 1) & suffix) {
                    LowerBound.Bound result = bound.compute(masks, from, target);
                    assertTrue(result.value() <= oracle.compute(masks, from, target).value());
                    assertEquals(result.value(), Long.bitCount(result.witness()));
                    assertEquals(result.witness(), result.witness() & target);
                    for (int i = from; i < masks.length; i++) {
                        assertTrue(Long.bitCount(masks[i] & result.witness()) <= 1);
                    }
                    assertEquals(result, bound.compute(masks, from, target));
                    checked++;
                    if (target == 0) {
                        break;
                    }
                }
            }
            assertArrayEquals(original, masks);
        }
        assertEquals(96_663, checked);
    }

    @Test
    void highestSupportedBitsAndNaturalTieOrderAreStable() {
        long r59 = 1L << 59;
        long r58 = 1L << 58;
        long[] masks = new long[18];
        masks[0] = r59;
        masks[17] = r59 | r58;
        assertEquals(new LowerBound.Bound(1, r58), bound.compute(masks, 17, r59 | r58));
        assertEquals(new LowerBound.Bound(0, 0), bound.compute(masks, 18, 0));
    }

    @Test
    void enhancedSearchReturnsTheSameSubsetWithNoMoreNodes() throws Exception {
        LowerBound combined = new MaxBound(new CountingBound(), bound);
        BoundComparison.Summary matrices = BoundComparison.compare(BoundComparison.feasibleMatrices(4, 4), combined);
        assertTrue(matrices.available(), matrices.unavailable());
        assertEquals(50625, matrices.instances());
        assertEquals(matrices.instances(), matrices.sameSubset());
        assertEquals(0, matrices.moreNodes());
        List<CoverageModel> samples = new java.util.ArrayList<>();
        for (SampleDatasets.Sample sample : SampleDatasets.ALL) {
            samples.add(SampleDatasets.load(sample));
        }
        BoundComparison.Summary real = BoundComparison.compare(samples, combined);
        assertTrue(real.available(), real.unavailable());
        assertEquals(samples.size(), real.instances());
        assertEquals(real.instances(), real.sameSubset());
        assertEquals(0, real.moreNodes());
    }
}
