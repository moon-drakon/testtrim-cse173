package testtrim.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * A finite coverage relation R ⊆ T × U together with the declared universe U.
 * Tests are kept in {@link NaturalOrder}; requirements keep their declared order.
 * Each test also carries a bit mask where bit j is set iff the test covers requirement j.
 */
public final class CoverageModel {

    public static final int MAX_TESTS = 18;
    public static final int MAX_REQUIREMENTS = 60;

    public static final String CSV_HEADER = "requirements";

    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_.\\-]{1,32}");

    private final String name;
    private final List<String> testIds;
    private final List<String> requirementIds;
    private final List<Set<String>> coverage;
    private final long[] masks;
    private final long universeMask;
    private final Map<String, Integer> testIndex;
    private final Map<String, Integer> requirementIndex;

    private CoverageModel(String name, List<String> requirementIds, Map<String, Set<String>> relation) {
        this.name = name;
        this.requirementIds = List.copyOf(requirementIds);
        this.requirementIndex = indexOf(this.requirementIds);

        List<String> sortedTests = new ArrayList<>(relation.keySet());
        sortedTests.sort(NaturalOrder.INSTANCE);
        this.testIds = List.copyOf(sortedTests);
        this.testIndex = indexOf(this.testIds);

        this.masks = new long[testIds.size()];
        List<Set<String>> sets = new ArrayList<>();
        for (int i = 0; i < testIds.size(); i++) {
            Set<String> covered = new LinkedHashSet<>();
            Set<String> declared = relation.get(testIds.get(i));
            for (String requirement : this.requirementIds) {
                if (declared.contains(requirement)) {
                    covered.add(requirement);
                    masks[i] |= 1L << requirementIndex.get(requirement);
                }
            }
            sets.add(Collections.unmodifiableSet(covered));
        }
        this.coverage = List.copyOf(sets);
        this.universeMask = this.requirementIds.isEmpty() ? 0L : -1L >>> (64 - this.requirementIds.size());
    }

    public static CoverageModel of(String name, List<String> requirements,
                                   Map<String, ? extends Collection<String>> testCoverage) throws DatasetException {
        if (requirements.size() > MAX_REQUIREMENTS) {
            throw new DatasetException("At most " + MAX_REQUIREMENTS + " requirements are supported, found "
                    + requirements.size() + ".");
        }
        if (testCoverage.size() > MAX_TESTS) {
            throw new DatasetException("At most " + MAX_TESTS + " tests are supported, found "
                    + testCoverage.size() + ".");
        }
        Set<String> universe = new LinkedHashSet<>();
        for (String requirement : requirements) {
            requireValidId(requirement, "requirement");
            if (!universe.add(requirement)) {
                throw new DatasetException("Requirement " + requirement + " is declared more than once.");
            }
        }
        Map<String, Set<String>> relation = new LinkedHashMap<>();
        for (Map.Entry<String, ? extends Collection<String>> entry : testCoverage.entrySet()) {
            String test = entry.getKey();
            validateTestId(test);
            Set<String> covered = new LinkedHashSet<>();
            for (String requirement : entry.getValue()) {
                if (!universe.contains(requirement)) {
                    throw new DatasetException("Test " + test + " covers unknown requirement " + requirement + ".");
                }
                if (!covered.add(requirement)) {
                    throw new DatasetException("Test " + test + " lists requirement " + requirement + " twice.");
                }
            }
            relation.put(test, covered);
        }
        return new CoverageModel(name, new ArrayList<>(universe), relation);
    }

    public static boolean isValidId(String id) {
        return id != null && ID.matcher(id).matches();
    }

    public static void validateTestId(String id) throws DatasetException {
        requireValidId(id, "test");
        if (CSV_HEADER.equalsIgnoreCase(id)) {
            throw new DatasetException("Test ID " + id + " is reserved for the requirements header.");
        }
    }

    private static void requireValidId(String id, String kind) throws DatasetException {
        if (!isValidId(id)) {
            throw new DatasetException("Invalid " + kind + " ID \"" + id
                    + "\": use 1-32 letters, digits, '_', '-' or '.'.");
        }
    }

    private static Map<String, Integer> indexOf(List<String> ids) {
        Map<String, Integer> index = new HashMap<>();
        for (int i = 0; i < ids.size(); i++) {
            index.put(ids.get(i), i);
        }
        return Collections.unmodifiableMap(index);
    }

    public String name() {
        return name;
    }

    public int testCount() {
        return testIds.size();
    }

    public int requirementCount() {
        return requirementIds.size();
    }

    public List<String> testIds() {
        return testIds;
    }

    public List<String> requirementIds() {
        return requirementIds;
    }

    public String testId(int index) {
        return testIds.get(index);
    }

    public String requirementId(int index) {
        return requirementIds.get(index);
    }

    public int indexOfTest(String id) {
        return testIndex.getOrDefault(id, -1);
    }

    public int indexOfRequirement(String id) {
        return requirementIndex.getOrDefault(id, -1);
    }

    public long mask(int testIndex) {
        return masks[testIndex];
    }

    public long[] masks() {
        return masks.clone();
    }

    public long universeMask() {
        return universeMask;
    }

    public boolean covers(int testIndex, int requirementIndex) {
        return (masks[testIndex] >>> requirementIndex & 1L) != 0;
    }

    public Set<String> coverageOf(int testIndex) {
        return coverage.get(testIndex);
    }

    /** The relation as plain sets, keyed by test ID in natural order. Used by the independent verifier. */
    public Map<String, Set<String>> coverageRelation() {
        Map<String, Set<String>> relation = new LinkedHashMap<>();
        for (int i = 0; i < testIds.size(); i++) {
            relation.put(testIds.get(i), coverage.get(i));
        }
        return Collections.unmodifiableMap(relation);
    }

    public int relationSize() {
        int pairs = 0;
        for (long mask : masks) {
            pairs += Long.bitCount(mask);
        }
        return pairs;
    }

    public long coverableMask() {
        long union = 0L;
        for (long mask : masks) {
            union |= mask;
        }
        return union;
    }

    public List<String> uncoverableRequirements() {
        return requirementsIn(universeMask & ~coverableMask());
    }

    public List<String> requirementsIn(long mask) {
        List<String> ids = new ArrayList<>(Long.bitCount(mask));
        for (int j = 0; j < requirementIds.size(); j++) {
            if ((mask >>> j & 1L) != 0) {
                ids.add(requirementIds.get(j));
            }
        }
        return ids;
    }

    public List<String> testsAt(Collection<Integer> indices) {
        List<String> ids = new ArrayList<>(indices.size());
        for (int index : indices) {
            ids.add(testIds.get(index));
        }
        return ids;
    }

    public CoverageModel withName(String newName) {
        return new CoverageModel(newName, requirementIds, new LinkedHashMap<>(coverageRelation()));
    }
}
