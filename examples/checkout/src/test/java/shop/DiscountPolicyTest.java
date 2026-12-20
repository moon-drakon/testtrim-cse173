package shop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class DiscountPolicyTest {

    private final DiscountPolicy policy = new DiscountPolicy();

    @Test
    void bulkDiscountOnTenUnitsOfOneProduct() {
        Cart cart = new Cart();
        cart.add(Catalog.OIL, 10);
        assertEquals(9_750, policy.discount(cart, null));
    }

    @Test
    void save10GivesTenPercentAboveTheMinimum() {
        Cart cart = new Cart();
        cart.add(Catalog.TEA, 4);
        assertEquals(12_800, policy.discount(cart, "save10"));
    }

    @Test
    void couponsBelowTheirMinimumGiveNothing() {
        Cart small = new Cart();
        small.add(Catalog.OIL, 2);
        assertEquals(0, policy.discount(small, "SAVE10"));
        Cart medium = new Cart();
        medium.add(Catalog.TEA, 3);
        assertEquals(15_000, policy.discount(medium, "FLAT150"));
    }

    @Test
    void rejectsUnknownCoupons() {
        Cart cart = new Cart();
        cart.add(Catalog.TEA, 1);
        assertThrows(IllegalArgumentException.class, () -> policy.discount(cart, "FREE100"));
    }
}
