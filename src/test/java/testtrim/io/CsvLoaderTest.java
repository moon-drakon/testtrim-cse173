package testtrim.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import testtrim.Datasets;
import testtrim.model.CoverageModel;
import testtrim.model.DatasetException;

class CsvLoaderTest {

    @Test
    void loadsTheCounterexample() throws DatasetException {
        CoverageModel model = CsvLoader.parse("demo", Datasets.COUNTEREXAMPLE);
        assertEquals(4, model.testCount());
        assertEquals(10, model.requirementCount());
        assertEquals(List.of("R4", "R5", "R9"), List.copyOf(model.coverageOf(1)));
    }

    @Test
    void ignoresCommentsBlankLinesBomAndTrailingCells() throws DatasetException {
        String csv = "\uFEFF# exported from a spreadsheet\n\nrequirements,R1,R2,R3\nT1,R1,,\n  T2 , R2 , R3 \n";
        CoverageModel model = CsvLoader.parse("x", csv);
        assertEquals(List.of("R1", "R2", "R3"), model.requirementIds());
        assertEquals(List.of("R1"), List.copyOf(model.coverageOf(0)));
        assertEquals(List.of("R2", "R3"), List.copyOf(model.coverageOf(1)));
    }

    @Test
    void acceptsTestsThatCoverNothing() throws DatasetException {
        CoverageModel model = CsvLoader.parse("x", "requirements,R1\nT1,R1\nT2\n");
        assertEquals(0L, model.mask(1));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
        "missing header        | T1,R1\\n                                  | Line 1: Expected the header",
        "empty file            | # only a comment\\n                       | The file is empty",
        "duplicate test        | requirements,R1\\nT1,R1\\nT1\\n             | Line 3: Duplicate test ID T1",
        "unknown requirement   | requirements,R1\\nT1,R9\\n                 | Line 2: Test T1 covers unknown requirement R9",
        "duplicate requirement | requirements,R1,R1\\n                     | Line 1: Requirement R1 is declared more than once",
        "repeated in row       | requirements,R1\\nT1,R1,R1\\n              | Line 2: Test T1 lists requirement R1 twice",
        "empty middle cell     | requirements,R1,R2\\nT1,,R2\\n              | Line 2: Empty cell in column 2",
        "quoted field          | requirements,R1\\n\"T1\",R1\\n               | Line 2: Quoted fields are not supported",
        "invalid id            | requirements,R1\\nT 1,R1\\n                | Line 2: Invalid test ID",
        "second header         | requirements,R1\\nrequirements,R1\\n       | Line 2: The requirements header appears more than once",
    })
    void reportsMalformedInputWithLineNumbers(String label, String csv, String expectedStart) {
        DatasetException error = assertThrows(DatasetException.class,
                () -> CsvLoader.parse("x", csv.replace("\\n", "\n")));
        assertTrue(error.getMessage().startsWith(expectedStart.trim()), error.getMessage());
    }

    @Test
    void enforcesTheTestLimitAtTheOffendingLine() {
        StringBuilder csv = new StringBuilder("requirements,R1\n");
        for (int i = 1; i <= CoverageModel.MAX_TESTS + 1; i++) {
            csv.append("T").append(i).append(",R1\n");
        }
        DatasetException error = assertThrows(DatasetException.class, () -> CsvLoader.parse("x", csv.toString()));
        assertEquals(CoverageModel.MAX_TESTS + 2, error.lineNumber());
    }

    @Test
    void enforcesTheRequirementLimit() {
        StringBuilder csv = new StringBuilder("requirements");
        for (int j = 1; j <= CoverageModel.MAX_REQUIREMENTS + 1; j++) {
            csv.append(",R").append(j);
        }
        DatasetException error = assertThrows(DatasetException.class, () -> CsvLoader.parse("x", csv.toString()));
        assertEquals(1, error.lineNumber());
    }

    @Test
    void writerOutputLoadsBackToTheSameRelation(@TempDir Path dir) throws Exception {
        CoverageModel original = Datasets.counterexample();
        Path file = dir.resolve("roundtrip.csv");
        CsvWriter.write(original, file);
        CoverageModel reloaded = CsvLoader.load(file);
        assertEquals("roundtrip", reloaded.name());
        assertEquals(original.coverageRelation(), reloaded.coverageRelation());
        assertEquals(original.requirementIds(), reloaded.requirementIds());
        assertTrue(Files.readString(file).startsWith("requirements,R1,R2"));
    }

    @Test
    void everyBundledSampleLoads() throws Exception {
        for (SampleDatasets.Sample sample : SampleDatasets.ALL) {
            assertNotNull(SampleDatasets.load(sample), sample.file());
        }
        CoverageModel max = SampleDatasets.load("max-size.csv");
        assertEquals(CoverageModel.MAX_TESTS, max.testCount());
        assertEquals(CoverageModel.MAX_REQUIREMENTS, max.requirementCount());
    }
}
