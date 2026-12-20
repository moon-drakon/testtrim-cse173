package testtrim.algorithms;

import java.util.ArrayList;
import java.util.List;
import testtrim.model.CoverageModel;

/**
 * Facts about a dataset and a chosen suite that explain the results: which selected tests
 * are redundant, which tests every cover must contain, and, for small inputs, the full
 * structure of the power set P(T).
 */
public final class CoverAnalysis {

    public static final int MAX_TESTS_FOR_POWER_SET = 16;

    /** Requirements that only {@code testId} covers within the suite. Empty means the test is redundant. */
    public record Contribution(String testId, List<String> uniqueRequirements) {

        public boolean redundant() {
            return uniqueRequirements.isEmpty();
        }
    }

    public record PowerSetSummary(long subsets, long covers, int minimumSize, long minimumCovers,
                                  long inclusionMinimalCount, List<List<String>> inclusionMinimalCovers, long exactCovers) {
    }

    private CoverAnalysis() {
    }

    public static List<Contribution> contributions(CoverageModel model, List<Integer> suite) {
        List<Contribution> result = new ArrayList<>();
        for (int position = 0; position < suite.size(); position++) {
            long others = 0L;
            for (int other = 0; other < suite.size(); other++) {
                if (other != position) {
                    others |= model.mask(suite.get(other));
                }
            }
            int test = suite.get(position);
            result.add(new Contribution(model.testId(test), model.requirementsIn(model.mask(test) & ~others)));
        }
        return result;
    }

    /** A cover is inclusion-minimal when no single test can be removed without losing coverage. */
    public static boolean isInclusionMinimal(CoverageModel model, List<Integer> suite) {
        long covered = 0;
        for (int test : suite) {
            covered |= model.mask(test);
        }
        return covered == model.universeMask() && contributions(model, suite).stream().noneMatch(Contribution::redundant);
    }

    /** Tests that are the only coverer of some requirement. Every cover contains them. */
    public static List<String> necessaryTests(CoverageModel model) {
        List<String> necessary = new ArrayList<>();
        for (int i = 0; i < model.testCount(); i++) {
            long others = 0L;
            for (int j = 0; j < model.testCount(); j++) {
                if (j != i) {
                    others |= model.mask(j);
                }
            }
            if ((model.mask(i) & ~others) != 0) {
                necessary.add(model.testId(i));
            }
        }
        return necessary;
    }

    /** Requirement IDs covered by two or more tests of the suite. Non-empty means the cover is not exact. */
    public static List<String> overlaps(CoverageModel model, List<Integer> suite) {
        long seen = 0L;
        long twice = 0L;
        for (int test : suite) {
            twice |= seen & model.mask(test);
            seen |= model.mask(test);
        }
        return model.requirementsIn(twice);
    }

    /** Walks all 2^n subsets. Only for n ≤ {@value #MAX_TESTS_FOR_POWER_SET}; returns null otherwise or if infeasible. */
    public static PowerSetSummary powerSet(CoverageModel model) {
        int n = model.testCount();
        long target = model.universeMask();
        if (n > MAX_TESTS_FOR_POWER_SET || (model.coverableMask() & target) != target) {
            return null;
        }
        long[] masks = model.masks();
        int subsets = 1 << n;
        long[] union = new long[subsets];
        boolean[] disjoint = new boolean[subsets];
        disjoint[0] = true;
        long covers = 0;
        long exactCovers = 0;
        int minimumSize = Integer.MAX_VALUE;
        long minimumCovers = 0;
        long minimalCount = 0;
        List<List<String>> inclusionMinimal = new ArrayList<>();
        for (int s = 1; s < subsets; s++) {
            int low = Integer.numberOfTrailingZeros(s);
            int rest = s & (s - 1);
            union[s] = union[rest] | masks[low];
            disjoint[s] = disjoint[rest] && (union[rest] & masks[low]) == 0;
        }
        for (int s = 0; s < subsets; s++) {
            if (union[s] != target) {
                continue;
            }
            covers++;
            int size = Integer.bitCount(s);
            if (size < minimumSize) {
                minimumSize = size;
                minimumCovers = 0;
            }
            if (size == minimumSize) {
                minimumCovers++;
            }
            if (disjoint[s]) {
                exactCovers++;
            }
            boolean minimal = true;
            for (int rest = s; rest != 0 && minimal; rest &= rest - 1) {
                int without = s & ~(rest & -rest);
                minimal = union[without] != target;
            }
            if (minimal) {
                minimalCount++;
            }
            if (minimal && inclusionMinimal.size() < 50) {
                List<String> ids = new ArrayList<>();
                for (int i = 0; i < n; i++) {
                    if ((s >>> i & 1) != 0) {
                        ids.add(model.testId(i));
                    }
                }
                inclusionMinimal.add(ids);
            }
        }
        inclusionMinimal.sort((a, b) -> a.size() != b.size() ? Integer.compare(a.size(), b.size()) : 0);
        return new PowerSetSummary(subsets, covers, minimumSize, minimumCovers, minimalCount,
                List.copyOf(inclusionMinimal), exactCovers);
    }
}
