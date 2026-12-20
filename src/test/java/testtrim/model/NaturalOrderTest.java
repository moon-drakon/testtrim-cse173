package testtrim.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class NaturalOrderTest {

    private final NaturalOrder order = NaturalOrder.INSTANCE;

    @Test
    void numbersCompareByValue() {
        List<String> ids = new ArrayList<>(List.of("T10", "T2", "T1", "T21", "T3"));
        ids.sort(order);
        assertEquals(List.of("T1", "T2", "T3", "T10", "T21"), ids);
    }

    @Test
    void plainStringOrderWouldDisagree() {
        assertTrue("T10".compareTo("T2") < 0);
        assertTrue(order.compare("T10", "T2") > 0);
    }

    @Test
    void leadingZerosStillGiveATotalOrder() {
        assertTrue(order.compare("T01", "T1") != 0);
        assertTrue(order.compare("T01", "T2") < 0);
        assertTrue(order.compare("TC09", "TC10") < 0);
    }

    @Test
    void prefixComesFirst() {
        assertTrue(order.compare("T", "T1") < 0);
        assertTrue(order.compare("Login", "LoginFail") < 0);
    }

    @Test
    void behavesAsATotalOrderOnRandomIds() {
        Random random = new Random(173);
        String alphabet = "AT0123_9";
        List<String> ids = new ArrayList<>();
        for (int k = 0; k < 60; k++) {
            StringBuilder id = new StringBuilder();
            int length = 1 + random.nextInt(4);
            for (int c = 0; c < length; c++) {
                id.append(alphabet.charAt(random.nextInt(alphabet.length())));
            }
            ids.add(id.toString());
        }
        for (String a : ids) {
            assertEquals(0, order.compare(a, a));
            for (String b : ids) {
                assertEquals(Integer.signum(order.compare(a, b)), -Integer.signum(order.compare(b, a)), a + " vs " + b);
                if (order.compare(a, b) == 0) {
                    assertEquals(a, b);
                }
                for (String c : ids) {
                    if (order.compare(a, b) < 0 && order.compare(b, c) < 0) {
                        assertTrue(order.compare(a, c) < 0, a + " < " + b + " < " + c);
                    }
                }
            }
        }
    }
}
