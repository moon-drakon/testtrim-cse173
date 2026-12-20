package testtrim.io;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import testtrim.model.CoverageModel;
import testtrim.model.DatasetException;

/** The CSV files in {@code data/}, packaged on the classpath under {@code samples/}. */
public final class SampleDatasets {

    public record Sample(String file, String title, String description) {
    }

    public static final List<Sample> ALL = List.of(
            new Sample("greedy-counterexample.csv", "Greedy counterexample",
                    "4 tests, 10 requirements. Greedy keeps 3 tests, the exact minimum is 2."),
            new Sample("greedy-redundant.csv", "Redundant greedy suite",
                    "4 requirements. A tie sends greedy to a suite that still contains a removable test."),
            new Sample("checkout-service.csv", "Checkout service",
                    "12 tests, 20 requirements for a fictional online checkout module."),
            new Sample("tie-break.csv", "Tie-break T2 vs T10",
                    "Identical tests T2 and T10. Natural order picks T2; plain string order would pick T10."),
            new Sample("infeasible.csv", "Infeasible dataset",
                    "The counterexample plus R11, which no test covers."),
            new Sample("empty-universe.csv", "Empty universe",
                    "No requirements are declared, so the empty suite is already a cover."),
            new Sample("max-size.csv", "Maximum supported size",
                    "18 tests and 60 requirements, the largest input TestTrim accepts."));

    private SampleDatasets() {
    }

    public static CoverageModel load(Sample sample) throws IOException, DatasetException {
        return load(sample.file());
    }

    public static CoverageModel load(String file) throws IOException, DatasetException {
        InputStream in = SampleDatasets.class.getResourceAsStream("/samples/" + file);
        if (in == null) {
            throw new IOException("Bundled sample not found: " + file);
        }
        String name = file.endsWith(".csv") ? file.substring(0, file.length() - 4) : file;
        return CsvLoader.load(name, in);
    }
}
