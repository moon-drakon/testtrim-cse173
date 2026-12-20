package shop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

class CheckoutTest {

    private final Checkout checkout = new Checkout();

    @Test
    void fullCheckoutWithBulkCouponAndFreeDelivery() {
        Cart cart = new Cart();
        cart.add(Catalog.RICE, 2);
        cart.add(Catalog.OIL, 10);
        Receipt receipt = checkout.checkout(cart, "SAVE10", Zone.DHAKA, false);
        assertEquals(new Receipt(12, 325_000, 41_275, 0, 283_725), receipt);
    }

    @Test
    void smallOrderOutsideDhakaPaysDelivery() {
        Cart cart = new Cart();
        cart.add(Catalog.TEA, 1);
        Receipt receipt = checkout.checkout(cart, null, Zone.OUTSIDE_DHAKA, false);
        assertEquals(new Receipt(1, 32_000, 0, 12_000, 44_000), receipt);
    }

    @Test
    void emptyCartIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> checkout.checkout(new Cart(), null, Zone.DHAKA, false));
    }

    @Test
    void receiptShowsAmountsInTaka() {
        String text = new Receipt(1, 123_450, 0, 6_000, 129_450).format();
        assertTrue(text.contains("Payable: Tk 1,294.50"), text);
    }

    @Disabled("Gift card payment is not implemented yet")
    @Test
    void giftCardReducesPayable() {
        assertTrue(false);
    }
}
