package testtrim;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import testtrim.io.CsvLoader;
import testtrim.model.CoverageModel;
import testtrim.model.DatasetException;

public final class Datasets {

    public static final String COUNTEREXAMPLE = """
            requirements,R1,R2,R3,R4,R5,R6,R7,R8,R9,R10
            T1,R1,R2,R3,R6,R7,R8
            T2,R4,R5,R9
            T3,R1,R2,R3,R4,R5
            T4,R6,R7,R8,R9,R10
            """;

    private Datasets() {
    }

    public static CoverageModel parse(String csv) {
        try {
            return CsvLoader.parse("test", csv);
        } catch (DatasetException e) {
            throw new AssertionError(e);
        }
    }

    public static CoverageModel counterexample() {
        return parse(COUNTEREXAMPLE);
    }

    /** Builds the instance whose Boolean matrix is encoded in {@code code}: bit (i·m + j) set iff test i covers requirement j. */
    public static CoverageModel fromCode(long code, int requirements, int tests) {
        List<String> universe = new ArrayList<>();
        for (int j = 1; j <= requirements; j++) {
            universe.add("R" + j);
        }
        Map<String, List<String>> relation = new LinkedHashMap<>();
        for (int i = 0; i < tests; i++) {
            List<String> covered = new ArrayList<>();
            for (int j = 0; j < requirements; j++) {
                if ((code >>> (i * requirements + j) & 1L) != 0) {
                    covered.add(universe.get(j));
                }
            }
            relation.put("T" + (i + 1), covered);
        }
        try {
            return CoverageModel.of("code-" + code, universe, relation);
        } catch (DatasetException e) {
            throw new AssertionError(e);
        }
    }
}
