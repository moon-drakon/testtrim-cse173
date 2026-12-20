package testtrim;

import java.util.Collection;
import java.util.Locale;

public final class Format {

    private Format() {
    }

    public static String duration(long nanos) {
        if (nanos < 1_000_000L) {
            return String.format(Locale.ROOT, "%.1f µs", nanos / 1_000.0);
        }
        return String.format(Locale.ROOT, "%.2f ms", nanos / 1_000_000.0);
    }

    public static String percent(double ratio) {
        return String.format(Locale.ROOT, "%.1f%%", ratio * 100);
    }

    public static String reduction(int original, int reduced) {
        if (original == 0) {
            return "0.0%";
        }
        return percent((double) (original - reduced) / original);
    }

    public static String set(Collection<String> ids) {
        return ids.isEmpty() ? "∅" : "{" + String.join(", ", ids) + "}";
    }

    public static String count(long value) {
        return String.format(Locale.ROOT, "%,d", value);
    }
}
