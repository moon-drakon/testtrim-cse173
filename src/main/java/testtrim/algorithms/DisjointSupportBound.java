
package testtrim.algorithms;

/**
 * Disjoint-support packing bound. Requirements with pairwise disjoint supports
 * must be covered by distinct tests, so the packing size is a lower bound.
 */
public final class DisjointSupportBound implements LowerBound {

    @Override
    public String name() {
        return "Disjoint support";
    }

    @Override
    public Bound compute(long[] masks, int from, long target) {

        // Nothing to cover.
        if (target == 0L) {
            return new Bound(0, 0L);
        }

        // sup(r) over masks[from..], one row per target bit.
        int[] rowBits = new int[Long.bitCount(target)];
        int[] rowSupports = new int[rowBits.length];

        int size = 0;
        long rest = target;

        while (rest != 0L) {
            int r = Long.numberOfTrailingZeros(rest);
            rest &= rest - 1;

            int support = 0;

            for (int i = from; i < masks.length; i++) {
                if ((masks[i] & (1L << r)) != 0L) {
                    support |= 1 << i;
                }
            }

            if (support == 0) {
                continue;
            }

            rowBits[size] = r;
            rowSupports[size] = support;
            size++;
        }

        // Smallest support first, ties by bit index.
        for (int j = 1; j < size; j++) {
            int bit = rowBits[j];
            int sup = rowSupports[j];
            int count = Integer.bitCount(sup);

            int k = j - 1;

            while (k >= 0 &&
                    (Integer.bitCount(rowSupports[k]) > count ||
                    (Integer.bitCount(rowSupports[k]) == count &&
                     rowBits[k] > bit))) {

                rowBits[k + 1] = rowBits[k];
                rowSupports[k + 1] = rowSupports[k];
                k--;
            }

            rowBits[k + 1] = bit;
            rowSupports[k + 1] = sup;
        }

        // Greedy packing of pairwise disjoint supports.
        int used = 0;
        long witness = 0L;

        for (int j = 0; j < size; j++) {
            int support = rowSupports[j];

            if ((support & used) == 0) {
                used |= support;
                witness |= 1L << rowBits[j];
            }
        }

        return new Bound(Long.bitCount(witness), witness);
    }
}