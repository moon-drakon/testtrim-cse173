package testtrim.verification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import testtrim.Datasets;
import testtrim.model.CoverageModel;

class CoverageVerifierTest {

    private final CoverageVerifier verifier = new CoverageVerifier();
    private final CoverageModel model = Datasets.counterexample();

    @Test
    void listsEveryWitnessForAValidSuite() {
        CoverageVerifier.Report report = verifier.verify(model, List.of("T3", "T4"));
        assertTrue(report.valid());
        assertEquals(List.of("T3"), report.witnesses().get("R1"));
        assertEquals(List.of("T4"), report.witnesses().get("R10"));
        assertEquals(1.0, report.coverageRatio());
    }

    @Test
    void witnessesShowOverlapInTheGreedySuite() {
        CoverageVerifier.Report report = verifier.verify(model, List.of("T1", "T2", "T4"));
        assertTrue(report.valid());
        assertEquals(List.of("T1", "T4"), report.witnesses().get("R6"));
        assertEquals(List.of("T2", "T4"), report.witnesses().get("R9"));
    }

    @Test
    void rejectsUnknownTestIds() {
        CoverageVerifier.Report report = verifier.verify(model, List.of("T3", "T4", "T9"));
        assertFalse(report.valid());
        assertEquals(List.of("T9"), report.unknownTests());
        assertTrue(report.missing().isEmpty());
    }

    @Test
    void rejectsDuplicateSelections() {
        CoverageVerifier.Report report = verifier.verify(model, List.of("T3", "T4", "T3"));
        assertFalse(report.valid());
        assertEquals(List.of("T3"), report.duplicateTests());
    }

    @Test
    void emptySuiteCoversOnlyTheEmptyUniverse() {
        CoverageVerifier.Report none = verifier.verify(model, List.of());
        assertFalse(none.valid());
        assertEquals(10, none.missing().size());

        CoverageVerifier.Report vacuous = verifier.verify(List.of(), Map.of("T1", Set.of()), List.of());
        assertTrue(vacuous.valid(), "for all r in the empty set ... is vacuously true");
        assertEquals("0/0", vacuous.coverageText());
        assertEquals(1.0, vacuous.coverageRatio());
    }

    @Test
    void refusesARelationOutsideTheDeclaredUniverse() {
        Map<String, Set<String>> broken = Map.of("T1", Set.of("R1", "R99"));
        assertThrows(IllegalArgumentException.class, () -> verifier.verify(List.of("R1"), broken, List.of("T1")));
    }
}
