package testtrim.lab;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;
import testtrim.model.CoverageModel;
import testtrim.model.DatasetException;

/**
 * Measured coverage relation between passing tests and source lines.
 *
 * <p>The universe is the set of lines the original suite covered. Lines covered by exactly the
 * same set of tests are merged into one block: S covers every line if and only if it covers every
 * block, so the minimum over blocks equals the minimum over lines, and the model stays within the
 * 60-requirement limit.
 */
public final class MeasuredMatrix {

    public record Block(String id, List<SourceLine> lines, List<String> tests) {
    }

    private final List<String> testIds;
    private final Map<String, TestCaseId> tests;
    private final Map<String, SortedSet<SourceLine>> linesByTest;
    private final SortedSet<SourceLine> baseline;
    private final SortedSet<SourceLine> uncovered;
    private final List<Block> blocks;

    private MeasuredMatrix(Map<String, TestCaseId> tests, Map<String, SortedSet<SourceLine>> linesByTest,
                           SortedSet<SourceLine> baseline, SortedSet<SourceLine> uncovered, List<Block> blocks) {
        this.testIds = List.copyOf(tests.keySet());
        this.tests = Collections.unmodifiableMap(tests);
        this.linesByTest = Collections.unmodifiableMap(linesByTest);
        this.baseline = Collections.unmodifiableSortedSet(baseline);
        this.uncovered = Collections.unmodifiableSortedSet(uncovered);
        this.blocks = List.copyOf(blocks);
    }

    /**
     * @param perTest  lines measured for each passing test, each in its own JVM
     * @param original lines measured for the whole original suite in one JVM
     */
    public static MeasuredMatrix build(Map<TestCaseId, SortedSet<SourceLine>> perTest, LineCoverage.Snapshot original)
            throws LabException {
        if (perTest.size() > CoverageModel.MAX_TESTS) {
            throw new LabException(LabException.Kind.UNSUPPORTED_SIZE, perTest.size()
                    + " passing tests; exact search supports at most " + CoverageModel.MAX_TESTS + ".");
        }
        Map<String, TestCaseId> ids = new LinkedHashMap<>();
        Map<String, SortedSet<SourceLine>> lines = new LinkedHashMap<>();
        int number = 1;
        for (TestCaseId test : new TreeSet<>(perTest.keySet())) {
            String id = String.format("T%02d", number++);
            ids.put(id, test);
            lines.put(id, Collections.unmodifiableSortedSet(new TreeSet<>(perTest.get(test))));
        }

        SortedSet<SourceLine> union = new TreeSet<>();
        lines.values().forEach(union::addAll);
        SortedSet<SourceLine> baseline = new TreeSet<>(original.covered());
        if (!union.equals(baseline)) {
            SortedSet<SourceLine> onlySuite = new TreeSet<>(baseline);
            onlySuite.removeAll(union);
            SortedSet<SourceLine> onlyIsolated = new TreeSet<>(union);
            onlyIsolated.removeAll(baseline);
            throw new LabException(LabException.Kind.INCONSISTENT_COVERAGE,
                    "Isolated per-test runs and the full suite cover different lines. Only in the full suite: "
                            + onlySuite + ". Only in isolated runs: " + onlyIsolated
                            + ". Tests may depend on each other or on run order.");
        }

        Map<String, List<SourceLine>> groups = new LinkedHashMap<>();
        Map<String, List<String>> groupTests = new LinkedHashMap<>();
        for (SourceLine line : baseline) {
            List<String> coverers = new ArrayList<>();
            for (Map.Entry<String, SortedSet<SourceLine>> entry : lines.entrySet()) {
                if (entry.getValue().contains(line)) {
                    coverers.add(entry.getKey());
                }
            }
            String key = String.join(",", coverers);
            groups.computeIfAbsent(key, k -> new ArrayList<>()).add(line);
            groupTests.putIfAbsent(key, List.copyOf(coverers));
        }
        if (groups.size() > CoverageModel.MAX_REQUIREMENTS) {
            throw new LabException(LabException.Kind.UNSUPPORTED_SIZE, groups.size()
                    + " distinct line blocks; the model supports at most " + CoverageModel.MAX_REQUIREMENTS + ".");
        }
        List<Block> blocks = new ArrayList<>();
        int block = 1;
        for (Map.Entry<String, List<SourceLine>> entry : groups.entrySet()) {
            blocks.add(new Block(String.format("B%02d", block++), List.copyOf(entry.getValue()), groupTests.get(entry.getKey())));
        }
        return new MeasuredMatrix(ids, lines, baseline, original.uncovered(), blocks);
    }

    public CoverageModel toModel(String name) {
        List<String> requirements = new ArrayList<>();
        Map<String, List<String>> relation = new LinkedHashMap<>();
        testIds.forEach(id -> relation.put(id, new ArrayList<>()));
        for (Block block : blocks) {
            requirements.add(block.id());
            block.tests().forEach(test -> relation.get(test).add(block.id()));
        }
        try {
            return CoverageModel.of(name, requirements, relation);
        } catch (DatasetException e) {
            throw new IllegalStateException("Measured matrix produced an invalid model", e);
        }
    }

    /** Line-level relation with line labels as requirement IDs, for verification without the 60-line limit. */
    public Map<String, java.util.Set<String>> lineRelation() {
        Map<String, java.util.Set<String>> relation = new LinkedHashMap<>();
        linesByTest.forEach((id, set) -> {
            java.util.Set<String> labels = new java.util.LinkedHashSet<>();
            set.forEach(line -> labels.add(line.key()));
            relation.put(id, labels);
        });
        return relation;
    }

    public List<String> baselineLabels() {
        List<String> labels = new ArrayList<>();
        baseline.forEach(line -> labels.add(line.key()));
        return labels;
    }

    public List<String> testIds() {
        return testIds;
    }

    public TestCaseId test(String id) {
        return tests.get(id);
    }

    public SortedSet<SourceLine> lines(String testId) {
        return linesByTest.get(testId);
    }

    public SortedSet<SourceLine> baseline() {
        return baseline;
    }

    public SortedSet<SourceLine> uncovered() {
        return uncovered;
    }

    public List<Block> blocks() {
        return blocks;
    }
}
