package testtrim.algorithms;

import java.util.List;

/** The maximum of several valid bounds is a valid bound. */
public final class MaxBound implements LowerBound {

    private final List<LowerBound> bounds;

    public MaxBound(LowerBound... bounds) {
        this.bounds = List.of(bounds);
    }

    @Override
    public String name() {
        StringBuilder name = new StringBuilder("max(");
        for (int i = 0; i < bounds.size(); i++) {
            name.append(i == 0 ? "" : ", ").append(bounds.get(i).name());
        }
        return name.append(')').toString();
    }

    @Override
    public Bound compute(long[] masks, int from, long target) {
        Bound best = new Bound(0, 0L);
        for (LowerBound bound : bounds) {
            Bound next = bound.compute(masks, from, target);
            if (next.value() > best.value()) {
                best = next;
            }
        }
        return best;
    }
}
