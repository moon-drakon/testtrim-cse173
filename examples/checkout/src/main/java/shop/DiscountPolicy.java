package shop;

import java.util.Locale;

public final class DiscountPolicy {

    public static final int BULK_QUANTITY = 10;
    public static final long SAVE10_MINIMUM = 100_000;
    public static final long FLAT150_MINIMUM = 80_000;

    public long discount(Cart cart, String coupon) {
        long bulk = 0;
        for (Cart.Line line : cart.lines()) {
            if (line.quantity() >= BULK_QUANTITY) {
                bulk += percent(line.total(), 5);
            }
        }
        long couponDiscount = coupon == null ? 0 : couponDiscount(cart.subtotal() - bulk, coupon);
        return Math.min(cart.subtotal(), bulk + couponDiscount);
    }

    private long couponDiscount(long amount, String coupon) {
        switch (coupon.trim().toUpperCase(Locale.ROOT)) {
            case "SAVE10":
                return amount >= SAVE10_MINIMUM ? percent(amount, 10) : 0;
            case "FLAT150":
                return amount >= FLAT150_MINIMUM ? 15_000 : 0;
            default:
                throw new IllegalArgumentException("Unknown coupon: " + coupon);
        }
    }

    static long percent(long amount, int percent) {
        return (amount * percent + 50) / 100;
    }
}
