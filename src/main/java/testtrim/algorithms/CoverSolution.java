package testtrim.algorithms;

import java.util.List;
import testtrim.model.CoverageModel;

/** Common view of a solver result. Infeasible results still report the best suite for the coverable part. */
public interface CoverSolution {

    String algorithmName();

    CoverageModel model();

    boolean feasible();

    List<Integer> selectedIndices();

    List<String> uncoverable();

    long elapsedNanos();

    default int size() {
        return selectedIndices().size();
    }

    default List<String> selectedIds() {
        return model().testsAt(selectedIndices());
    }

    default long coveredMask() {
        long union = 0L;
        for (int index : selectedIndices()) {
            union |= model().mask(index);
        }
        return union;
    }
}
