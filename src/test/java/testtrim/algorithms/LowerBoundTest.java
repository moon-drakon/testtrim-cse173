package testtrim.algorithms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.Test;
import testtrim.Datasets;
import testtrim.io.SampleDatasets;
import testtrim.model.CoverageModel;
import testtrim.verification.BoundWitnessValidator;

class LowerBoundTest {

    @Test
    void countingBoundMatchesTheSolverFormula() throws Exception {
        for (SampleDatasets.Sample sample : SampleDatasets.ALL) {
            CoverageModel model = SampleDatasets.load(sample);
            long target = model.universeMask() & model.coverableMask();
            assertEquals(ExactSetCoverSolver.countingLowerBound(model.masks(), target),
                    new CountingBound().compute(model.masks(), 0, target).value(), sample.file());
        }
    }

    @Test
    void maxBoundTakesTheLargestValue() {
        long[] masks = Datasets.counterexample().masks();
        long target = Datasets.counterexample().universeMask();
        LowerBound.Bound bound = new MaxBound(new CountingBound(), new BruteForceBound()).compute(masks, 0, target);
        assertEquals(2, bound.value());
    }

    @Test
    void anExtraValidBoundNeverChangesTheResultAndNeverAddsNodes() throws Exception {
        List<Iterable<CoverageModel>> sources = List.of(BoundComparison.feasibleMatrices(3, 4),
                BoundComparison.feasibleMatrices(4, 3), samples());
        for (Iterable<CoverageModel> source : sources) {
            BoundComparison.Summary summary = BoundComparison.compare(source, new BruteForceBound());
            assertTrue(summary.available());
            assertEquals(summary.instances(), summary.sameSubset());
            assertEquals(0, summary.moreNodes());
            for (BoundComparison.Row row : summary.rows()) {
                assertTrue(row.enhancedBound() <= row.minimum(), row.dataset());
                assertTrue(row.enhancedNodes() <= row.baselineNodes(), row.dataset());
            }
        }
    }

    @Test
    void researchAndBoundStudyRejectOutOfRangeShapesBeforeBuildingMatrices() {
        assertThrows(IllegalArgumentException.class, () -> BoundComparison.feasibleMatrices(1, 19));
        assertThrows(IllegalArgumentException.class, () -> BoundComparison.feasibleMatrices(65536, 65536));
        assertThrows(IllegalArgumentException.class, () -> ExhaustiveStudy.matrix(0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> ExhaustiveStudy.run(65536, 65536));
    }

    @Test
    void harnessReportsAnUnavailableBound() {
        LowerBound unfinished = new LowerBound() {
            @Override
            public String name() {
                return "Unfinished";
            }

            @Override
            public Bound compute(long[] masks, int from, long target) {
                throw new UnsupportedOperationException("not yet");
            }
        };
        BoundComparison.Summary summary = BoundComparison.compare(List.of(Datasets.counterexample()), unfinished);
        assertFalse(summary.available());
        assertEquals("not yet", summary.unavailable());
        BoundComparison.Timing timing = BoundComparison.time(List.of(Datasets.counterexample()), unfinished, 3);
        assertTrue(timing.baselineNanos() > 0);
        assertEquals(-1, timing.enhancedNanos());
        assertEquals(new BoundComparison.Baseline(1, 7, 4), BoundComparison.baseline(List.of(Datasets.counterexample())));
    }

    @Test
    void harnessTimesBothSolversAndTotalsPrunedBranches() throws Exception {
        List<CoverageModel> models = samples();
        BoundComparison.Timing timing = BoundComparison.time(models, new BruteForceBound(), 3);
        assertEquals(3, timing.runs());
        assertTrue(timing.baselineNanos() > 0 && timing.enhancedNanos() > 0);
        BoundComparison.Summary summary = BoundComparison.compare(models, new BruteForceBound());
        assertEquals(summary.baselinePruned(), BoundComparison.baseline(models).pruned());
        assertTrue(summary.enhancedPruned() >= 0);
        assertThrows(IllegalArgumentException.class, () -> BoundComparison.time(models, new BruteForceBound(), 0));
    }

    @Test
    void witnessValidatorChecksDisjointSupports() {
        CoverageModel demo = Datasets.counterexample();
        long r1 = 1L << demo.indexOfRequirement("R1");
        long r4 = 1L << demo.indexOfRequirement("R4");
        long r10 = 1L << demo.indexOfRequirement("R10");
        BoundWitnessValidator validator = new BoundWitnessValidator();
        assertTrue(validator.validate(demo, new LowerBound.Bound(2, r1 | r10)).valid());
        BoundWitnessValidator.Result overlap = validator.validate(demo, new LowerBound.Bound(2, r1 | r4));
        assertFalse(overlap.valid());
        assertTrue(overlap.problems().get(0).contains("T3"), overlap.problems().toString());
        assertFalse(validator.validate(demo, new LowerBound.Bound(3, r1 | r10)).valid());
        assertFalse(validator.validate(demo, new LowerBound.Bound(2, r1 | r10 | Long.MIN_VALUE)).valid());
    }

    private static List<CoverageModel> samples() throws Exception {
        List<CoverageModel> models = new java.util.ArrayList<>();
        for (SampleDatasets.Sample sample : SampleDatasets.ALL) {
            CoverageModel model = SampleDatasets.load(sample);
            if (model.testCount() <= 12) {
                models.add(model);
            }
        }
        return models;
    }
}
