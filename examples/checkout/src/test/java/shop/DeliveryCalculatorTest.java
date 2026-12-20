package shop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class DeliveryCalculatorTest {

    private final DeliveryCalculator delivery = new DeliveryCalculator();

    @Test
    void standardChargeDependsOnZone() {
        assertEquals(6_000, delivery.charge(Zone.DHAKA, 150_000, false));
        assertEquals(12_000, delivery.charge(Zone.OUTSIDE_DHAKA, 150_000, false));
    }

    @Test
    void deliveryIsFreeFromExactlyTwoThousandTaka() {
        assertEquals(0, delivery.charge(Zone.DHAKA, 200_000, false));
    }

    @Test
    void expressIsOnlyAvailableInDhaka() {
        assertEquals(16_000, delivery.charge(Zone.DHAKA, 50_000, true));
        assertThrows(IllegalArgumentException.class, () -> delivery.charge(Zone.OUTSIDE_DHAKA, 50_000, true));
    }
}
