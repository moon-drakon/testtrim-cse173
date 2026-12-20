package testtrim.cli;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import testtrim.Format;
import testtrim.algorithms.CoverAnalysis;
import testtrim.algorithms.CoverSolution;
import testtrim.io.CsvWriter;
import testtrim.lab.ExampleProject;
import testtrim.lab.LabException;
import testtrim.lab.LabTools;
import testtrim.lab.MeasuredMatrix;
import testtrim.lab.SourceLine;
import testtrim.lab.TestOutcome;
import testtrim.lab.TestingLab;

final class LabCommand {

    private final PrintStream out;
    private final PrintStream err;

    LabCommand(PrintStream out, PrintStream err) {
        this.out = out;
        this.err = err;
    }

    int run(String[] args) {
        ExampleProject project = ExampleProject.CHECKOUT;
        int timing = 0;
        Path work = null;
        Path csv = null;
        try {
            for (int i = 0; i < args.length; i++) {
                String arg = args[i];
                if (arg.equals("--timing")) {
                    if (timing != 0 || i + 1 == args.length) {
                        throw new IllegalArgumentException("Specify --timing once with a repetition count.");
                    }
                    try {
                        timing = Integer.parseInt(args[++i]);
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException("--timing expects a whole number.");
                    }
                    if (timing < 1 || timing > TestingLab.MAX_TIMING_REPETITIONS) {
                        throw new IllegalArgumentException("--timing expects 1 to " + TestingLab.MAX_TIMING_REPETITIONS + " repetitions.");
                    }
                } else if (arg.equals("--work") && i + 1 < args.length) {
                    work = Path.of(args[++i]);
                } else if (arg.equals("--csv") && i + 1 < args.length) {
                    csv = Path.of(args[++i]);
                } else if (ExampleProject.byId(arg) != null) {
                    project = ExampleProject.byId(arg);
                } else {
                    err.println("Unknown lab argument: " + arg + ". Examples: checkout, checkout-defect.");
                    return CommandLineApp.USAGE;
                }
            }
        } catch (IllegalArgumentException e) {
            err.println(e.getMessage());
            return CommandLineApp.USAGE;
        }
        try {
            if (work == null) {
                work = TestingLab.defaultWorkDir(project);
            }
            TestingLab lab = new TestingLab(LabTools.locate(), work, Duration.ofSeconds(90));
            out.println("Project " + project.id() + ": " + project.description());
            out.println("Work folder " + work.toAbsolutePath());
            lab.prepare(project);
            out.println("Compiled " + lab.workspace().fingerprint().size() + " application classes, fingerprint "
                    + lab.workspace().fingerprintSummary());

            TestingLab.Original original = lab.runOriginal();
            out.println();
            out.println("Original suite (one JVM, JaCoCo attached)");
            for (TestOutcome outcome : original.run().outcomes()) {
                out.printf("  %-8s %s%s%n", outcome.status(), outcome.id().simpleName(),
                        outcome.message().isBlank() ? "" : "  [" + outcome.message() + "]");
            }
            out.printf("  %d passed, %d failed, %d errors, %d intentionally disabled, %d skipped or aborted%n",
                    original.run().count(TestOutcome.Status.PASSED), original.run().count(TestOutcome.Status.FAILED),
                    original.run().count(TestOutcome.Status.ERROR), original.run().count(TestOutcome.Status.DISABLED),
                    original.run().count(TestOutcome.Status.SKIPPED));
            out.printf("  Lines: %d of %d executable lines covered, %d uncovered%n",
                    original.coverage().covered().size(), original.coverage().executable().size(),
                    original.coverage().uncovered().size());
            if (original.blocked()) {
                out.println();
                out.println("BLOCKED: the original suite has failures or unexpected skips/aborts. Resolve them before minimising.");
                return CommandLineApp.TESTS_FAILED;
            }

            TestingLab.Optimization opt = lab.collectAndOptimize(null);
            MeasuredMatrix matrix = opt.matrix();
            out.println();
            out.println("Measured matrix: " + matrix.testIds().size() + " passing tests x " + matrix.baseline().size()
                    + " covered lines, merged into " + matrix.blocks().size() + " blocks of identical coverage");
            for (String id : matrix.testIds()) {
                out.printf("  %s  %-55s %3d lines%n", id, matrix.test(id).simpleName(), matrix.lines(id).size());
            }
            out.println();
            for (MeasuredMatrix.Block block : matrix.blocks()) {
                out.printf("  %s  covered by %-24s %s%n", block.id(), String.join(",", block.tests()), ranges(block.lines()));
            }
            out.println();
            out.println("Uncovered executable lines (outside the target): " + ranges(List.copyOf(matrix.uncovered())));
            if (csv != null) {
                CsvWriter.write(opt.model(), csv);
                out.println("Wrote block matrix to " + csv);
            }

            out.println();
            report("Greedy", opt.greedy(), opt.greedyLines().valid(), matrix);
            report("Exact ", opt.exact(), opt.exactLines().valid(), matrix);
            out.println("  Greedy inclusion-minimal: "
                    + CoverAnalysis.isInclusionMinimal(opt.model(), opt.greedy().selectedIndices()));

            boolean preserved = true;
            for (CoverSolution solution : List.of(opt.greedy(), opt.exact())) {
                TestingLab.ReducedCheck check = lab.verifyReduced(solution);
                out.println();
                out.printf("Reduced suite %s rerun (one JVM, JaCoCo attached): %d of %d passed%n",
                        solution.algorithmName(), check.run().count(TestOutcome.Status.PASSED), check.selectedIds().size());
                out.printf("  Covered %d lines; missing from baseline %d; outside baseline %d -> %s%n",
                        check.coverage().covered().size(), check.missing().size(), check.extra().size(),
                        check.preserved() ? "BASELINE PRESERVED" : "MISMATCH");
                if (!check.allPassed()) {
                    check.run().outcomes().stream().filter(o -> o.status() != TestOutcome.Status.PASSED)
                            .forEach(o -> out.printf("  %s %s: %s%n", o.status(), o.id().selector(), o.message()));
                }
                if (!check.missing().isEmpty() || !check.extra().isEmpty()) {
                    out.println("  Missing: " + ranges(List.copyOf(check.missing())));
                    out.println("  Extra: " + ranges(List.copyOf(check.extra())));
                }
                preserved &= check.preserved();
            }

            if (!preserved) {
                out.println("Reduced rerun verification failed. Review the test outcomes and line differences above.");
                return CommandLineApp.INVALID;
            }

            if (project == ExampleProject.CHECKOUT) {
                out.println();
                out.println("Fault check: both suites run against " + ExampleProject.CHECKOUT_DEFECT.id()
                        + " (" + ExampleProject.CHECKOUT_DEFECT.description() + ")");
                for (CoverSolution solution : List.of(opt.greedy(), opt.exact())) {
                    TestingLab.FaultCheck fault = lab.faultCheck(ExampleProject.CHECKOUT_DEFECT, solution);
                    out.printf("  original suite: %s; reduced %s suite: %s%n",
                            fault.originalDetects() ? "detects the defect" : "misses the defect",
                            solution.algorithmName(),
                            fault.reducedDetects() ? "detects the defect" : "misses the defect");
                }
            }

            if (timing > 0) {
                TestingLab.Timing t = lab.time(opt.exact(), timing, null);
                out.println();
                out.printf("Wall time per JVM run, no coverage agent, median of %d: original %s, reduced (exact) %s%n",
                        timing, CommandLineApp.ascii(Format.duration(t.originalMedian())),
                        CommandLineApp.ascii(Format.duration(t.reducedMedian())));
                out.println("  Includes JVM start-up. Solver time is reported separately and is not part of this.");
            }
            out.println();
            out.println("Both passing reduced reruns covered exactly the original measured source-line set.");
            return CommandLineApp.OK;
        } catch (LabException e) {
            err.println(e.kind().title() + ": " + e.getMessage());
            return CommandLineApp.LAB_ERROR;
        } catch (IOException e) {
            err.println("Lab error: " + e.getMessage());
            return CommandLineApp.LAB_ERROR;
        }
    }

    private void report(String name, CoverSolution solution, boolean linesValid, MeasuredMatrix matrix) {
        StringBuilder names = new StringBuilder();
        for (String id : solution.selectedIds()) {
            names.append(names.isEmpty() ? "" : ", ").append(id);
        }
        out.printf("%s: %d of %d tests {%s}, line check %s, solver %s%n", name, solution.size(),
                matrix.testIds().size(), names, linesValid ? "VALID" : "REJECTED",
                CommandLineApp.ascii(Format.duration(solution.elapsedNanos())));
    }

    static String ranges(List<SourceLine> lines) {
        StringBuilder text = new StringBuilder();
        String file = null;
        int start = -1;
        int previous = -1;
        for (SourceLine line : lines) {
            if (line.file().equals(file) && line.line() == previous + 1) {
                previous = line.line();
                continue;
            }
            appendRange(text, file, start, previous);
            if (!line.file().equals(file)) {
                text.append(text.isEmpty() ? "" : "; ").append(line.label().substring(0, line.label().indexOf(':'))).append(' ');
                file = line.file();
            } else {
                text.append(',');
            }
            start = line.line();
            previous = line.line();
        }
        appendRange(text, file, start, previous);
        return text.isEmpty() ? "none" : text.toString();
    }

    private static void appendRange(StringBuilder text, String file, int start, int end) {
        if (file == null) {
            return;
        }
        text.append(start == end ? String.valueOf(start) : start + "-" + end);
    }
}
