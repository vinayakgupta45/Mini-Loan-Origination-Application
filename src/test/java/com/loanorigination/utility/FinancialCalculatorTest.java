package com.loanorigination.utility;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FinancialCalculatorTest {

    @Test
    void calculateEmi_educationLoan_matchesExpectedRoundedValue() {
        BigDecimal emi = FinancialCalculator.calculateEmi(
                new BigDecimal("300000.00"),
                new BigDecimal("10.00"),
                60
        );
        assertEquals(new BigDecimal("6374.11"), emi);
    }

    @Test
    void calculateEmi_personalLoan_matchesExpectedRoundedValue() {
        BigDecimal emi = FinancialCalculator.calculateEmi(
                new BigDecimal("200000.00"),
                new BigDecimal("12.00"),
                36
        );
        assertEquals(new BigDecimal("6642.86"), emi);
    }

    @Test
    void calculateFoir_matchesExpectedPercentage() {
        BigDecimal foir = FinancialCalculator.calculateFoir(
                new BigDecimal("2000.00"),
                new BigDecimal("6374.11"),
                new BigDecimal("30000.00")
        );
        assertEquals(new BigDecimal("27.91"), foir);
    }

    @Test
    void calculateEmi_invalidInputs_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () ->
                FinancialCalculator.calculateEmi(BigDecimal.ZERO, new BigDecimal("12.00"), 12));
        assertThrows(IllegalArgumentException.class, () ->
                FinancialCalculator.calculateEmi(new BigDecimal("100000"), new BigDecimal("12.00"), 0));
    }

    @Test
    void calculateFoir_zeroIncome_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () ->
                FinancialCalculator.calculateFoir(BigDecimal.ZERO, new BigDecimal("5000"), BigDecimal.ZERO));
    }
}
