package testtrim.algorithms;

/** Test-only bound: the true minimum, by trying every subset of masks[from..]. Valid by definition. */
final class BruteForceBound implements LowerBound {

    @Override
    public String name() {
        return "Brute force";
    }

    @Override
    public Bound compute(long[] masks, int from, long target) {
        int n = masks.length - from;
        int best = Integer.MAX_VALUE;
        for (int s = 0; s < 1 << n; s++) {
            long union = 0;
            for (int i = 0; i < n; i++) {
                if ((s >>> i & 1) != 0) {
                    union |= masks[from + i];
                }
            }
            if ((union & target) == target) {
                best = Math.min(best, Integer.bitCount(s));
            }
        }
        return new Bound(best == Integer.MAX_VALUE ? masks.length + 1 : best, 0L);
    }
}
