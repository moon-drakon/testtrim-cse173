package shop;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Cart {

    public static final int MAX_QUANTITY = 50;

    public record Line(Product product, int quantity) {

        public long total() {
            return product.unitPrice() * quantity;
        }
    }

    private final Map<String, Line> lines = new LinkedHashMap<>();

    public void add(Product product, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be at least 1");
        }
        Line current = lines.get(product.sku());
        int total = (current == null ? 0 : current.quantity()) + quantity;
        if (total > MAX_QUANTITY) {
            throw new IllegalArgumentException("At most " + MAX_QUANTITY + " units of " + product.sku());
        }
        lines.put(product.sku(), new Line(product, total));
    }

    public void remove(String sku) {
        if (lines.remove(sku) == null) {
            throw new IllegalArgumentException("Not in cart: " + sku);
        }
    }

    public int quantityOf(String sku) {
        Line line = lines.get(sku);
        return line == null ? 0 : line.quantity();
    }

    public int itemCount() {
        int count = 0;
        for (Line line : lines.values()) {
            count += line.quantity();
        }
        return count;
    }

    public long subtotal() {
        long sum = 0;
        for (Line line : lines.values()) {
            sum += line.total();
        }
        return sum;
    }

    public Collection<Line> lines() {
        return List.copyOf(lines.values());
    }

    public boolean isEmpty() {
        return lines.isEmpty();
    }
}
