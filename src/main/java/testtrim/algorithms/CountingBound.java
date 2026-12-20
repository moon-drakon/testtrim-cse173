package testtrim.algorithms;

/** k tests cover at most k · d requirements, where d is the largest |C(t) ∩ target|, so k ≥ ⌈|target| / d⌉. */
public final class CountingBound implements LowerBound {

    @Override
    public String name() {
        return "Counting";
    }

    @Override
    public Bound compute(long[] masks, int from, long target) {
        int remaining = Long.bitCount(target);
        if (remaining == 0) {
            return new Bound(0, 0L);
        }
        int largest = 0;
        for (int i = from; i < masks.length; i++) {
            largest = Math.max(largest, Long.bitCount(masks[i] & target));
        }
        return new Bound(largest == 0 ? masks.length + 1 : (remaining + largest - 1) / largest, 0L);
    }
}
