package org.compiere.recognition.support;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AccrualRecognitionTest {

    @Test
    void accumulatesOneShareOfThePlanPerMonth() {
        assertAmount("100", "600", 6, 1);
        assertAmount("200", "600", 6, 2);
    }

    @Test
    void recognizesTheExactTotalInTheLastMonth() {
        assertAmount("1000", "1000", 3, 3);
    }

    @Test
    void neverExceedsTheTotalAfterTheLastMonth() {
        assertAmount("600", "600", 6, 7);
        assertAmount("-600", "-600", 6, 8);
    }

    private void assertAmount(String expected, String total, int months, int recognizedMonths) {
        BigDecimal amount = AccrualRecognition.getAccumulatedAmount(new BigDecimal(total), months, recognizedMonths);
        assertEquals(0, new BigDecimal(expected).compareTo(amount), "was " + amount);
    }
}
