package shop;

public final class DeliveryCalculator {

    public static final long FREE_FROM = 200_000;
    public static final long EXPRESS_FEE = 10_000;

    public long charge(Zone zone, long amountAfterDiscount, boolean express) {
        if (zone == null) {
            throw new IllegalArgumentException("Delivery zone is required");
        }
        long charge = switch (zone) {
            case DHAKA -> 6_000;
            case OUTSIDE_DHAKA -> 12_000;
        };
        if (amountAfterDiscount >= FREE_FROM) {
            charge = 0;
        }
        if (express) {
            if (zone != Zone.DHAKA) {
                throw new IllegalArgumentException("Express delivery is only available in Dhaka");
            }
            charge += EXPRESS_FEE;
        }
        return charge;
    }
}
