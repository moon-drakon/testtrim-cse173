package testtrim.cli;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import testtrim.Format;
import testtrim.algorithms.BoundComparison;
import testtrim.algorithms.CountingBound;
import testtrim.algorithms.CoverAnalysis;
import testtrim.algorithms.DisjointSupportBound;
import testtrim.algorithms.LowerBound;
import testtrim.algorithms.MaxBound;
import testtrim.algorithms.CoverSolution;
import testtrim.algorithms.ExactSetCoverSolver;
import testtrim.algorithms.ExhaustiveStudy;
import testtrim.algorithms.GreedyCoverSolver;
import testtrim.io.CsvLoader;
import testtrim.io.SampleDatasets;
import testtrim.model.CoverageModel;
import testtrim.model.DatasetException;
import testtrim.verification.CoverageVerifier;

public final class CommandLineApp {

    public static final int OK = 0;
    public static final int INFEASIBLE = 2;
    public static final int INVALID = 3;
    public static final int USAGE = 64;
    public static final int INPUT_ERROR = 65;
    public static final int TESTS_FAILED = 4;
    public static final int LAB_ERROR = 70;

    private final PrintStream out;
    private final PrintStream err;

    public CommandLineApp(PrintStream out, PrintStream err) {
        this.out = out;
        this.err = err;
    }

    public int run(String... args) {
        if (args.length == 0 || args[0].equals("help") || args[0].equals("--help") || args[0].equals("-h")) {
            usage(out);
            return OK;
        }
        try {
            return switch (args[0]) {
                case "solve" -> solve(rest(args, 1));
                case "verify" -> verify(rest(args, 2));
                case "research" -> research(rest(args, 2));
                case "benchmark" -> benchmark(rest(args, 1));
                case "samples" -> samples();
                case "lab" -> new LabCommand(out, err).run(rest(args, 0));
                case "bounds" -> bounds(rest(args, 0));
                default -> {
                    err.println("Unknown command: " + args[0]);
                    usage(err);
                    yield USAGE;
                }
            };
        } catch (UsageException e) {
            err.println(e.getMessage());
            usage(err);
            return USAGE;
        } catch (DatasetException e) {
            err.println("Invalid dataset: " + e.getMessage());
            return INPUT_ERROR;
        } catch (IOException e) {
            err.println("Cannot read input: " + e.getMessage());
            return INPUT_ERROR;
        }
    }

    private static final class UsageException extends Exception {
        UsageException(String message) {
            super(message);
        }
    }

    private static String[] rest(String[] args, int required) throws UsageException {
        String[] rest = Arrays.copyOfRange(args, 1, args.length);
        if (rest.length < required) {
            throw new UsageException("Missing arguments for " + args[0] + ".");
        }
        return rest;
    }

    private static void usage(PrintStream stream) {
        stream.println("""
                TestTrim - explainable test-suite minimizer using set cover

                Usage:
                  testtrim                              open the desktop application
                  testtrim solve <file.csv | sample>    run greedy and exact search, then verify both
                  testtrim verify <file.csv | sample> <T1,T2,...>
                                                        check whether a suite covers every requirement
                  testtrim research <m> <n> [<m> <n> ...]
                                                        compare greedy and exact on all 2^(m*n) matrices
                  testtrim benchmark <file.csv | sample> [runs]
                                                        median solver times over repeated runs
                  testtrim samples                      list the bundled sample datasets
                  testtrim bounds [runs]                compare baseline pruning with max(counting,
                                                        disjoint-support): nodes, pruned, median time
                  testtrim lab [checkout | checkout-defect] [--timing N] [--work DIR] [--csv FILE]
                                                        run real JUnit tests, measure line coverage with
                                                        JaCoCo, minimise and verify the reduced suite

                Exit codes: 0 ok, 2 infeasible dataset, 3 suite rejected, 4 original tests failed,
                64 usage error, 65 bad input, 70 lab error.""");
    }

    private CoverageModel load(String source) throws IOException, DatasetException {
        Path path = Path.of(source);
        if (Files.exists(path)) {
            return CsvLoader.load(path);
        }
        String file = source.endsWith(".csv") ? source : source + ".csv";
        for (SampleDatasets.Sample sample : SampleDatasets.ALL) {
            if (sample.file().equals(file)) {
                return SampleDatasets.load(sample);
            }
        }
        throw new IOException("No such file or bundled sample: " + source);
    }

    private int samples() {
        for (SampleDatasets.Sample sample : SampleDatasets.ALL) {
            out.printf("  %-28s %s%n", sample.file().replace(".csv", ""), sample.description());
        }
        return OK;
    }

    private int solve(String[] args) throws IOException, DatasetException {
        CoverageModel model = load(args[0]);
        GreedyCoverSolver.Result greedy = new GreedyCoverSolver().solve(model);
        ExactSetCoverSolver.Result exact = new ExactSetCoverSolver().solve(model);
        CoverageVerifier verifier = new CoverageVerifier();

        out.printf("Dataset %s: %d tests, %d requirements, %d coverage pairs%n",
                model.name(), model.testCount(), model.requirementCount(), model.relationSize());
        if (!exact.feasible()) {
            out.println("INFEASIBLE: no test covers " + ascii(Format.set(exact.uncoverable()))
                    + ". Results below cover every coverable requirement.");
        }
        out.println();
        out.println("Greedy set cover");
        for (GreedyCoverSolver.Step step : greedy.steps()) {
            out.printf("  step %d: %-6s +%d %s%s%n", step.number(), step.testId(), step.gain(),
                    ascii(Format.set(step.newlyCovered())),
                    step.tiedWith().isEmpty() ? "" : "   (tie with " + String.join(", ", step.tiedWith()) + ")");
        }
        printSolution(model, greedy, verifier);

        out.println();
        out.println("Exact subset search");
        out.printf("  counting lower bound: %d%n", exact.lowerBound());
        for (ExactSetCoverSolver.Level level : exact.levels()) {
            if (level.skippedByBound()) {
                out.printf("  k=%d: skipped, below the counting bound%n", level.k());
            } else {
                out.printf("  k=%d: C(%d,%d) = %s subsets, %s search nodes, %s branches pruned -> %s%n", level.k(),
                        model.testCount(), level.k(), Format.count(level.combinations()), Format.count(level.work()),
                        Format.count(level.pruned()), level.found() ? (exact.feasible() ? "cover found" : "partial target covered") : "no cover");
            }
        }
        printSolution(model, exact, verifier);

        out.println();
        if (!exact.feasible()) {
            out.printf("Coverable subset only: greedy %d tests; exact %d tests. No cover exists for the declared universe.%n",
                    greedy.size(), exact.size());
            return INFEASIBLE;
        }
        boolean minimal = CoverAnalysis.isInclusionMinimal(model, greedy.selectedIndices());
        out.printf("Greedy suite is %sinclusion-minimal.%n", minimal ? "" : "not ");
        if (greedy.size() > exact.size()) {
            out.printf("Greedy uses %d more test(s) than the minimum.%s%n", greedy.size() - exact.size(),
                    minimal ? " Minimal does not mean minimum." : "");
        } else {
            out.println("Greedy matches the minimum on this dataset.");
        }
        out.printf("Reduction: %d -> %d tests (%s fewer tests; runtime savings are not implied).%n",
                model.testCount(), exact.size(), Format.reduction(model.testCount(), exact.size()));
        out.println("Timing: run \"testtrim benchmark " + args[0] + "\" for medians over repeated runs.");
        return OK;
    }

    private void printSolution(CoverageModel model, CoverSolution solution, CoverageVerifier verifier) {
        CoverageVerifier.Report report = verifier.verify(model, solution.selectedIds());
        out.printf("  selected %s, %d test(s), coverage %s, %s%n", ascii(Format.set(solution.selectedIds())),
                solution.size(), report.coverageText(), report.valid() ? "VERIFIED" : "NOT A COVER");
    }

    private int verify(String[] args) throws IOException, DatasetException {
        CoverageModel model = load(args[0]);
        List<String> suite = new ArrayList<>();
        for (String id : args[1].split(",")) {
            if (!id.isBlank()) {
                suite.add(id.trim());
            }
        }
        CoverageVerifier.Report report = new CoverageVerifier().verify(model, suite);
        out.printf("Suite %s on %s: %s%n", ascii(Format.set(suite)), model.name(), report.valid() ? "VALID" : "REJECTED");
        out.printf("Coverage %s (%s)%n", report.coverageText(), Format.percent(report.coverageRatio()));
        report.witnesses().forEach((requirement, tests) ->
                out.printf("  %-8s %s%n", requirement, tests.isEmpty() ? "MISSING" : "covered by " + String.join(", ", tests)));
        if (!report.missing().isEmpty()) {
            out.println("Missing: " + String.join(", ", report.missing()));
        }
        if (!report.unknownTests().isEmpty()) {
            out.println("Unknown test IDs: " + String.join(", ", report.unknownTests()));
        }
        if (!report.duplicateTests().isEmpty()) {
            out.println("Listed more than once: " + String.join(", ", report.duplicateTests()));
        }
        return report.valid() ? OK : INVALID;
    }

    private int research(String[] args) throws UsageException {
        if (args.length % 2 != 0) {
            throw new UsageException("research expects pairs of <requirements> <tests>.");
        }
        int[] dimensions = new int[args.length];
        for (int a = 0; a < args.length; a += 2) {
            int m;
            int n;
            try {
                m = Integer.parseInt(args[a]);
                n = Integer.parseInt(args[a + 1]);
            } catch (NumberFormatException e) {
                throw new UsageException("research expects whole numbers.");
            }
            try {
                ExhaustiveStudy.validateDimensions(m, n);
            } catch (IllegalArgumentException e) {
                throw new UsageException(e.getMessage());
            }
            dimensions[a] = m;
            dimensions[a + 1] = n;
        }
        for (int a = 0; a < dimensions.length; a += 2) {
            int m = dimensions[a];
            int n = dimensions[a + 1];
            long start = System.nanoTime();
            ExhaustiveStudy.Tally t = ExhaustiveStudy.run(m, n);
            long elapsed = System.nanoTime() - start;
            out.printf("|U|=%d |T|=%d: %s matrices, %s feasible, greedy > exact on %s (%s of feasible), "
                            + "without any tie: %s, greedy suite not inclusion-minimal: %s, worst gap %d  [%s]%n",
                    m, n, Format.count(t.matrices()), Format.count(t.feasible()), Format.count(t.greedyWorse()),
                    Format.percent(t.feasible() == 0 ? 0 : (double) t.greedyWorse() / t.feasible()),
                    Format.count(t.greedyWorseWithoutTie()), Format.count(t.greedyNotInclusionMinimal()),
                    t.worstGap(), ascii(Format.duration(elapsed)));
            if (t.firstCounterexample() != null) {
                out.println("  first counterexample: " + t.firstCounterexample());
            }
        }
        return OK;
    }

    private int benchmark(String[] args) throws IOException, DatasetException, UsageException {
        if (args.length > 2) {
            throw new UsageException("benchmark accepts at most one run count.");
        }
        int runs;
        try {
            runs = args.length > 1 ? Integer.parseInt(args[1]) : 21;
        } catch (NumberFormatException e) {
            throw new UsageException("runs must be a whole number.");
        }
        if (runs < 1 || runs > 10_000) {
            throw new UsageException("runs must be between 1 and 10000.");
        }
        CoverageModel model = load(args[0]);
        GreedyCoverSolver greedy = new GreedyCoverSolver();
        ExactSetCoverSolver pruned = new ExactSetCoverSolver(ExactSetCoverSolver.Strategy.PRUNED);
        ExactSetCoverSolver plain = new ExactSetCoverSolver(ExactSetCoverSolver.Strategy.PLAIN);
        for (int warm = 0; warm < 5; warm++) {
            greedy.solve(model);
            pruned.solve(model);
            plain.solve(model);
        }
        long[] g = new long[runs];
        long[] p = new long[runs];
        long[] e = new long[runs];
        for (int r = 0; r < runs; r++) {
            g[r] = greedy.solve(model).elapsedNanos();
            p[r] = pruned.solve(model).elapsedNanos();
            e[r] = plain.solve(model).elapsedNanos();
        }
        ExactSetCoverSolver.Result pr = pruned.solve(model);
        ExactSetCoverSolver.Result pl = plain.solve(model);
        out.printf("Dataset %s: %d tests, %d requirements, %d runs after 5 warm-up runs (%s, %s)%n",
                model.name(), model.testCount(), model.requirementCount(), runs,
                System.getProperty("java.vm.name"), System.getProperty("java.version"));
        out.printf("  greedy          median %s%n", ascii(Format.duration(median(g))));
        String target = pr.feasible() ? "minimum" : "minimum for coverable subset only";
        if (!pr.feasible()) {
            out.println("INFEASIBLE for the declared universe. Uncoverable: " + ascii(Format.set(pr.uncoverable())));
        }
        out.printf("  exact (pruned)  median %s, %s search nodes, %s %d%n",
                ascii(Format.duration(median(p))), Format.count(pr.totalWork()), target, pr.size());
        out.printf("  exact (plain)   median %s, %s subsets evaluated, %s %d%n",
                ascii(Format.duration(median(e))), Format.count(pl.totalWork()), target, pl.size());
        return OK;
    }

    private static long median(long[] values) {
        long[] sorted = values.clone();
        Arrays.sort(sorted);
        return sorted[sorted.length / 2];
    }

    private int bounds(String[] args) throws IOException, DatasetException, UsageException {
        if (args.length > 1) {
            throw new UsageException("bounds accepts at most one run count.");
        }
        int runs;
        try {
            runs = args.length == 1 ? Integer.parseInt(args[0]) : 5;
        } catch (NumberFormatException e) {
            throw new UsageException("runs must be a whole number.");
        }
        if (runs < 1 || runs > 100) {
            throw new UsageException("runs must be between 1 and 100.");
        }
        LowerBound bound = new MaxBound(new CountingBound(), new DisjointSupportBound());
        List<CoverageModel> samples = new ArrayList<>();
        for (SampleDatasets.Sample sample : SampleDatasets.ALL) {
            samples.add(SampleDatasets.load(sample));
        }
        out.println("Exact search, PRUNED, baseline counting bound vs " + bound.name());
        out.printf("Work is counted in search nodes. Time is the median of %d passes over all instances, "
                + "after one warm-up pass, in milliseconds (%s, %s).%n", runs,
                System.getProperty("java.vm.name"), System.getProperty("java.version"));
        printBounds("bundled samples", samples, bound, runs, true);
        for (int[] shape : new int[][] {{3, 4}, {4, 3}, {4, 4}}) {
            List<CoverageModel> models = new ArrayList<>();
            BoundComparison.feasibleMatrices(shape[0], shape[1]).forEach(models::add);
            printBounds(shape[0] + "x" + shape[1] + " feasible matrices", models, bound, runs, false);
        }
        return OK;
    }

    private void printBounds(String title, List<CoverageModel> models, LowerBound bound, int runs, boolean rows) {
        out.println();
        out.println(title);
        BoundComparison.Summary summary = BoundComparison.compare(models, bound);
        BoundComparison.Timing timing = BoundComparison.time(models, bound, runs);
        if (!summary.available()) {
            BoundComparison.Baseline base = BoundComparison.baseline(models);
            out.printf("  baseline: %d instances, %d nodes, %d pruned, %s%n", base.instances(), base.nodes(),
                    base.pruned(), millis(timing.baselineNanos()));
            out.println("  enhanced: not available: " + summary.unavailable());
            return;
        }
        if (rows) {
            for (BoundComparison.Row row : summary.rows()) {
                out.printf("  %-24s min %2d  bound %2d -> %2d  nodes %7d -> %7d  pruned %6d -> %6d  same subset %s%n",
                        row.dataset(), row.minimum(), row.baselineBound(), row.enhancedBound(), row.baselineNodes(),
                        row.enhancedNodes(), row.baselinePruned(), row.enhancedPruned(),
                        row.sameSubset() ? "yes" : "NO");
            }
        }
        out.printf("  %d instances, same subset in %d, tighter root bound in %d, fewer nodes in %d, more nodes in %d%n",
                summary.instances(), summary.sameSubset(), summary.tighterRootBound(), summary.fewerNodes(),
                summary.moreNodes());
        out.printf("  nodes  %d -> %d%n", summary.baselineNodes(), summary.enhancedNodes());
        out.printf("  pruned %d -> %d%n", summary.baselinePruned(), summary.enhancedPruned());
        out.printf("  time   %s -> %s%n", millis(timing.baselineNanos()), millis(timing.enhancedNanos()));
    }

    private static String millis(long nanos) {
        return String.format(Locale.ROOT, "%.3f ms", nanos / 1_000_000.0);
    }

    static String ascii(String text) {
        return text.replace("µs", "us").replace("∅", "{}");
    }
}
