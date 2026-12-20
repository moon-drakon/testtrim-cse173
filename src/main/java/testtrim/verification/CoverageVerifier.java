package testtrim.verification;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import testtrim.model.CoverageModel;

/**
 * Checks a proposed suite against the coverage relation using only {@link Set} operations.
 * It does not touch the bit masks the solvers use, so a defect in the mask code shows up here.
 *
 * <p>It decides feasibility: ∀r ∈ U ∃t ∈ S : (t, r) ∈ R. It says nothing about optimality.
 */
public final class CoverageVerifier {

    public record Report(boolean valid, int coveredCount, int requirementCount,
                         Map<String, List<String>> witnesses, List<String> missing,
                         List<String> unknownTests, List<String> duplicateTests) {

        public double coverageRatio() {
            return requirementCount == 0 ? 1.0 : (double) coveredCount / requirementCount;
        }

        public String coverageText() {
            return coveredCount + "/" + requirementCount;
        }
    }

    public Report verify(CoverageModel model, Collection<String> suite) {
        return verify(model.requirementIds(), model.coverageRelation(), suite);
    }

    public Report verify(List<String> universe, Map<String, Set<String>> relation, Collection<String> suite) {
        List<String> unknown = new ArrayList<>();
        List<String> duplicates = new ArrayList<>();
        Set<String> chosen = new LinkedHashSet<>();
        for (String test : suite) {
            if (!relation.containsKey(test)) {
                unknown.add(test);
            } else if (!chosen.add(test)) {
                duplicates.add(test);
            }
        }

        Map<String, List<String>> witnesses = new LinkedHashMap<>();
        List<String> missing = new ArrayList<>();
        for (String requirement : universe) {
            List<String> coveredBy = new ArrayList<>();
            for (String test : chosen) {
                if (relation.get(test).contains(requirement)) {
                    coveredBy.add(test);
                }
            }
            witnesses.put(requirement, List.copyOf(coveredBy));
            if (coveredBy.isEmpty()) {
                missing.add(requirement);
            }
        }

        Set<String> declared = Set.copyOf(universe);
        for (String test : chosen) {
            for (String requirement : relation.get(test)) {
                if (!declared.contains(requirement)) {
                    throw new IllegalArgumentException("Relation pair (" + test + ", " + requirement
                            + ") is outside T × U");
                }
            }
        }

        boolean valid = missing.isEmpty() && unknown.isEmpty() && duplicates.isEmpty();
        return new Report(valid, universe.size() - missing.size(), universe.size(), witnesses,
                List.copyOf(missing), List.copyOf(unknown), List.copyOf(duplicates));
    }
}
