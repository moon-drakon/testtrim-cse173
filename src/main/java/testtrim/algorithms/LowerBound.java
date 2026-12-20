package testtrim.algorithms;

/**
 * A lower bound on how many tests are needed to cover {@code target} using only
 * {@code masks[from]}, {@code masks[from + 1]}, ... Callers guarantee that the union of those
 * masks contains {@code target}.
 *
 * <p>A bound is valid when it never exceeds the true minimum. The exact solver uses it to skip
 * whole levels at the root and to cut branches whose remaining slots are too few. A valid bound
 * never changes the returned subset; it only reduces search work.
 */
public interface LowerBound {

    /**
     * @param value   the bound
     * @param witness requirement bits that justify the bound, or 0 when the bound has no
     *                requirement-level witness (the counting bound)
     */
    record Bound(int value, long witness) {
    }

    String name();

    Bound compute(long[] masks, int from, long target);
}
