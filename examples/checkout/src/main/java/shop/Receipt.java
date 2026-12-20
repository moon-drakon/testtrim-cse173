package shop;

public record Receipt(int items, long subtotal, long discount, long delivery, long payable) {

    public String format() {
        return String.join("\n",
                "Items: " + items,
                "Subtotal: " + Money.format(subtotal),
                "Discount: -" + Money.format(discount),
                "Delivery: " + Money.format(delivery),
                "Payable: " + Money.format(payable));
    }
}
