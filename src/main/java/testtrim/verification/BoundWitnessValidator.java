package testtrim.verification;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import testtrim.algorithms.LowerBound;
import testtrim.model.CoverageModel;

/**
 * Checks a disjoint-support witness with plain sets, independently of the bit-mask code that
 * produced it. A witness is valid when every witness requirement has at least one coverer, no
 * test covers two witness requirements, and the bound value equals the witness size.
 */
public final class BoundWitnessValidator {

    public record Result(boolean valid, List<String> witness, List<String> problems) {
    }

    public Result validate(CoverageModel model, LowerBound.Bound bound) {
        List<String> witness = model.requirementsIn(bound.witness());
        List<String> problems = new ArrayList<>();
        if ((bound.witness() & ~model.universeMask()) != 0) {
            problems.add("Witness contains requirements outside the declared universe.");
        }
        if (witness.size() != bound.value()) {
            problems.add("Bound value " + bound.value() + " differs from witness size " + witness.size() + ".");
        }
        for (String requirement : witness) {
            boolean covered = false;
            for (int t = 0; t < model.testCount(); t++) {
                covered |= model.coverageOf(t).contains(requirement);
            }
            if (!covered) {
                problems.add(requirement + " is covered by no test.");
            }
        }
        for (int t = 0; t < model.testCount(); t++) {
            Set<String> covers = model.coverageOf(t);
            List<String> shared = witness.stream().filter(covers::contains).toList();
            if (shared.size() > 1) {
                problems.add(model.testId(t) + " covers " + String.join(" and ", shared) + ", so their supports overlap.");
            }
        }
        return new Result(problems.isEmpty(), witness, List.copyOf(problems));
    }
}
