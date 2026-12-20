package testtrim.verification;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.TreeSet;

/**
 * Independent oracle for the minimum cover size. States are sets of covered requirements;
 * an edge adds one test. Breadth-first search reaches each state first at its shortest
 * distance, so the distance of the fully covered state is the minimum number of tests.
 * It shares no code with the subset-search solver and does not use bit masks.
 */
public final class BfsOracle {

    private BfsOracle() {
    }

    /** Minimum tests needed to cover every requirement that some test covers. */
    public static int minimumCoverSize(List<String> universe, Map<String, Set<String>> relation) {
        Set<String> goal = new TreeSet<>();
        for (Set<String> covered : relation.values()) {
            goal.addAll(covered);
        }
        goal.retainAll(Set.copyOf(universe));

        Set<String> start = Collections.emptySet();
        Map<Set<String>, Integer> distance = new HashMap<>();
        distance.put(start, 0);
        Queue<Set<String>> queue = new ArrayDeque<>();
        queue.add(start);
        while (!queue.isEmpty()) {
            Set<String> state = queue.remove();
            if (state.equals(goal)) {
                return distance.get(state);
            }
            for (Set<String> covered : relation.values()) {
                Set<String> next = new HashSet<>(state);
                next.addAll(covered);
                next.retainAll(goal);
                Set<String> frozen = Set.copyOf(next);
                if (!distance.containsKey(frozen)) {
                    distance.put(frozen, distance.get(state) + 1);
                    queue.add(frozen);
                }
            }
        }
        throw new IllegalStateException("goal is the union of all tests, so it is always reachable");
    }
}
