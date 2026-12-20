package testtrim.algorithms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import testtrim.Datasets;
import testtrim.io.SampleDatasets;
import testtrim.model.CoverageModel;

class CoverAnalysisTest {

    private final CoverageModel model = Datasets.counterexample();

    @Test
    void greedySuiteContributionsMatchTheHandProof() {
        List<CoverAnalysis.Contribution> parts = CoverAnalysis.contributions(model, List.of(0, 1, 3));
        assertEquals(List.of("R1", "R2", "R3"), parts.get(0).uniqueRequirements());
        assertEquals(List.of("R4", "R5"), parts.get(1).uniqueRequirements());
        assertEquals(List.of("R10"), parts.get(2).uniqueRequirements());
        assertTrue(CoverAnalysis.isInclusionMinimal(model, List.of(0, 1, 3)));
        assertFalse(CoverAnalysis.isInclusionMinimal(model, List.of(0, 2, 3)));
    }

    @Test
    void anIrredundantPartialSuiteIsNotAnInclusionMinimalCover() throws Exception {
        assertFalse(CoverAnalysis.isInclusionMinimal(SampleDatasets.load("infeasible.csv"), List.of(0, 1, 3)));
        assertFalse(CoverAnalysis.isInclusionMinimal(Datasets.counterexample(), List.of(2)));
    }

    @Test
    void t4IsTheOnlyNecessaryTest() {
        assertEquals(List.of("T4"), CoverAnalysis.necessaryTests(model));
    }

    @Test
    void powerSetOfTheCounterexample() {
        CoverAnalysis.PowerSetSummary summary = CoverAnalysis.powerSet(model);
        assertEquals(16, summary.subsets());
        assertEquals(5, summary.covers());
        assertEquals(2, summary.minimumSize());
        assertEquals(1, summary.minimumCovers());
        assertEquals(2, summary.inclusionMinimalCount());
        assertEquals(List.of(List.of("T3", "T4"), List.of("T1", "T2", "T4")), summary.inclusionMinimalCovers());
        assertEquals(1, summary.exactCovers(), "only {T3,T4} partitions U; the other covers overlap");
    }

    @Test
    void overlapsShowWhyACoverIsNotAnExactCover() {
        assertEquals(List.of("R6", "R7", "R8", "R9"), CoverAnalysis.overlaps(model, List.of(0, 1, 3)));
        assertTrue(CoverAnalysis.overlaps(model, List.of(2, 3)).isEmpty());
    }

    @Test
    void powerSetIsSkippedWhenInfeasibleOrTooLarge() throws Exception {
        assertNull(CoverAnalysis.powerSet(SampleDatasets.load("infeasible.csv")));
        assertNull(CoverAnalysis.powerSet(SampleDatasets.load("max-size.csv")));
    }
}
