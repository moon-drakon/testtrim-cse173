package shop;

import java.util.Locale;

public final class Money {

    private Money() {
    }

    public static String format(long paisa) {
        return String.format(Locale.ROOT, "Tk %,d.%02d", paisa / 100, Math.abs(paisa % 100));
    }
}
