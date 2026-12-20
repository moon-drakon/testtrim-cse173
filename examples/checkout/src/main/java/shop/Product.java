package shop;

public record Product(String sku, String name, long unitPrice) {

    public Product {
        if (sku == null || sku.isBlank()) {
            throw new IllegalArgumentException("SKU is required");
        }
        if (unitPrice <= 0) {
            throw new IllegalArgumentException("Unit price must be positive: " + sku);
        }
    }
}
