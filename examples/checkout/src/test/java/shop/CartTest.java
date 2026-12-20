package shop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CartTest {

    @Test
    void addsQuantitiesForTheSameProduct() {
        Cart cart = new Cart();
        cart.add(Catalog.RICE, 2);
        cart.add(Catalog.RICE, 3);
        assertEquals(5, cart.quantityOf("RICE-5KG"));
        assertEquals(5, cart.itemCount());
        assertEquals(325_000, cart.subtotal());
    }

    @Test
    void rejectsZeroQuantity() {
        Cart cart = new Cart();
        assertThrows(IllegalArgumentException.class, () -> cart.add(Catalog.TEA, 0));
        assertTrue(cart.isEmpty());
    }

    @Test
    void rejectsMoreThanFiftyUnitsOfOneProduct() {
        Cart cart = new Cart();
        cart.add(Catalog.OIL, 30);
        assertThrows(IllegalArgumentException.class, () -> cart.add(Catalog.OIL, 21));
        assertEquals(30, cart.quantityOf("OIL-1L"));
    }

    @Test
    void removesALineAndRejectsUnknownProducts() {
        Cart cart = new Cart();
        cart.add(Catalog.OIL, 1);
        cart.remove("OIL-1L");
        assertTrue(cart.isEmpty());
        assertThrows(IllegalArgumentException.class, () -> cart.remove("OIL-1L"));
    }

    @Test
    void rejectsProductsWithoutPrice() {
        assertThrows(IllegalArgumentException.class, () -> new Product("FREE-1", "Sample", 0));
        assertThrows(IllegalArgumentException.class, () -> new Product(" ", "No SKU", 100));
    }
}
