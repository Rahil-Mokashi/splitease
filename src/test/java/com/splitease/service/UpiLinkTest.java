package com.splitease.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.math.BigDecimal;
import org.junit.Test;

/** The UPI hand-off link. All IDs are made up. */
public class UpiLinkTest {

    @Test
    public void encodesNamesAndNotesAndWritesTwoDecimals() {
        assertEquals("upi://pay?pa=aditi.demo@example&pn=Aditi%20%26%20Co&am=450.50&cu=INR&tn=Rent%20%2B%20Wi-Fi%3F%20100%25",
                UpiLink.build("aditi.demo@example", "Aditi & Co", new BigDecimal("450.5"), "Rent + Wi-Fi? 100%"));
        assertTrue(UpiLink.build("a.b@example", "A", new BigDecimal("1000000"), "x").contains("&am=1000000.00&"));
    }

    @Test
    public void longNotesAreCut() {
        assertTrue(UpiLink.build("a.b@example", "A", BigDecimal.ONE, "x".repeat(90)).endsWith("&tn=" + "x".repeat(50)));
    }

    @Test
    public void noLinkWithoutAValidId() {
        assertNull(UpiLink.build(null, "A", BigDecimal.ONE, "x"));
        for (String bad : new String[] {"", "aditi", "@example", "aditi@", "a b@example", "aditi@exa&am=9", "aditi@example.com"}) {
            assertFalse(bad, UpiLink.isValidId(bad));
        }
    }
}
