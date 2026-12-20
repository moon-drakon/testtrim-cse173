package testtrim.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import testtrim.Datasets;

class CoverageModelTest {

    @Test
    void masksMatchTheRelation() {
        CoverageModel model = Datasets.counterexample();
        for (int i = 0; i < model.testCount(); i++) {
            for (int j = 0; j < model.requirementCount(); j++) {
                assertEquals(model.coverageOf(i).contains(model.requirementId(j)), model.covers(i, j));
            }
        }
        assertEquals(0b0011100111L, model.mask(0));
        assertEquals(0b1111111111L, model.universeMask());
        assertEquals(19, model.relationSize());
    }

    @Test
    void testsAreSortedNaturallyRegardlessOfInputOrder() throws DatasetException {
        Map<String, List<String>> relation = new LinkedHashMap<>();
        relation.put("T10", List.of("A"));
        relation.put("T2", List.of());
        relation.put("T1", List.of("A"));
        CoverageModel model = CoverageModel.of("x", List.of("A"), relation);
        assertEquals(List.of("T1", "T2", "T10"), model.testIds());
    }

    @Test
    void universeOfSixtyFitsInALong() throws DatasetException {
        List<String> universe = new ArrayList<>();
        for (int j = 0; j < CoverageModel.MAX_REQUIREMENTS; j++) {
            universe.add("R" + j);
        }
        CoverageModel model = CoverageModel.of("x", universe, Map.of("T1", universe));
        assertEquals(60, Long.bitCount(model.universeMask()));
        assertEquals(model.universeMask(), model.mask(0));
        assertTrue(model.uncoverableRequirements().isEmpty());
    }

    @Test
    void rejectsInputsOutsideTheContract() {
        assertThrows(DatasetException.class, () -> CoverageModel.of("x", List.of("A", "A"), Map.of()));
        assertThrows(DatasetException.class, () -> CoverageModel.of("x", List.of("A"), Map.of("T1", List.of("B"))));
        assertThrows(DatasetException.class, () -> CoverageModel.of("x", List.of("A"), Map.of("T1", List.of("A", "A"))));
        assertThrows(DatasetException.class, () -> CoverageModel.of("x", List.of("bad id"), Map.of()));
        assertThrows(DatasetException.class, () -> CoverageModel.of("x", List.of(), Map.of("", List.of())));

        Map<String, List<String>> tooMany = new LinkedHashMap<>();
        for (int i = 0; i <= CoverageModel.MAX_TESTS; i++) {
            tooMany.put("T" + i, List.of());
        }
        assertThrows(DatasetException.class, () -> CoverageModel.of("x", List.of(), tooMany));

        List<String> wide = new ArrayList<>();
        for (int j = 0; j <= CoverageModel.MAX_REQUIREMENTS; j++) {
            wide.add("R" + j);
        }
        assertThrows(DatasetException.class, () -> CoverageModel.of("x", wide, Map.of()));
    }

    @Test
    void relationViewIsReadOnlyAndUsesSets() {
        CoverageModel model = Datasets.counterexample();
        Map<String, Set<String>> relation = model.coverageRelation();
        assertEquals(Set.of("R4", "R5", "R9"), relation.get("T2"));
        assertThrows(UnsupportedOperationException.class, () -> relation.get("T2").add("R1"));
        assertFalse(relation.containsKey("T5"));
    }
}
