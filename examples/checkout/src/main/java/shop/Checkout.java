package shop;

public final class Checkout {

    private final DiscountPolicy discounts = new DiscountPolicy();
    private final DeliveryCalculator delivery = new DeliveryCalculator();

    public Receipt checkout(Cart cart, String coupon, Zone zone, boolean express) {
        if (cart == null || cart.isEmpty()) {
            throw new IllegalArgumentException("Cart is empty");
        }
        long subtotal = cart.subtotal();
        long discount = discounts.discount(cart, coupon);
        long afterDiscount = subtotal - discount;
        long deliveryCharge = delivery.charge(zone, afterDiscount, express);
        return new Receipt(cart.itemCount(), subtotal, discount, deliveryCharge, afterDiscount + deliveryCharge);
    }
}
