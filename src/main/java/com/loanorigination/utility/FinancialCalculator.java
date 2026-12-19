package com.loanorigination.utility;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * Performs financial calculations (EMI and FOIR) strictly using BigDecimal
 * to avoid floating-point precision errors.
 */
public final class FinancialCalculator {

    private static final BigDecimal MONTHS_IN_YEAR = BigDecimal.valueOf(12);
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final MathContext CALC_PRECISION = MathContext.DECIMAL128;

    private FinancialCalculator() {
        // Utility class
    }

    /**
     * Calculates monthly EMI using the formula:
     * EMI = P * r * (1 + r)^n / ((1 + r)^n - 1)
     * where r = annualInterestRate / 12 / 100 and n = tenureMonths.
     *
     * @param principal          Requested loan amount (must be > 0)
     * @param annualInterestRate Annual interest rate percentage, e.g. 12.00 (must be >= 0)
     * @param tenureMonths       Loan tenure in months (must be > 0)
     * @return Monthly EMI rounded to 2 decimal places (HALF_UP)
     */
    public static BigDecimal calculateEmi(BigDecimal principal,
                                          BigDecimal annualInterestRate,
                                          int tenureMonths) {
        if (principal == null || principal.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Principal amount must be greater than zero.");
        }
        if (annualInterestRate == null || annualInterestRate.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Annual interest rate cannot be negative.");
        }
        if (tenureMonths <= 0) {
            throw new IllegalArgumentException("Tenure in months must be greater than zero.");
        }

        // Handle 0% interest cleanly without division by zero
        if (annualInterestRate.compareTo(BigDecimal.ZERO) == 0) {
            return principal.divide(BigDecimal.valueOf(tenureMonths), 2, RoundingMode.HALF_UP);
        }

        // r = annualInterestRate / 12 / 100
        BigDecimal monthlyRate = annualInterestRate
                .divide(MONTHS_IN_YEAR, CALC_PRECISION)
                .divide(HUNDRED, CALC_PRECISION);

        // (1 + r)^n
        BigDecimal onePlusR = BigDecimal.ONE.add(monthlyRate, CALC_PRECISION);
        BigDecimal growthFactor = onePlusR.pow(tenureMonths, CALC_PRECISION);

        // Numerator: P * r * (1 + r)^n
        BigDecimal numerator = principal
                .multiply(monthlyRate, CALC_PRECISION)
                .multiply(growthFactor, CALC_PRECISION);

        // Denominator: (1 + r)^n - 1
        BigDecimal denominator = growthFactor.subtract(BigDecimal.ONE, CALC_PRECISION);

        return numerator.divide(denominator, 2, RoundingMode.HALF_UP);
    }

    /**
     * Calculates FOIR (Fixed Obligation to Income Ratio) percentage using:
     * FOIR = ((existingMonthlyObligations + roundedEmi) / monthlyNetIncome) * 100
     *
     * @param existingMonthlyObligations Existing monthly EMIs/obligations (>= 0)
     * @param roundedEmi                 Proposed monthly EMI (>= 0)
     * @param monthlyNetIncome           Applicant's monthly net income (> 0)
     * @return FOIR percentage rounded to 2 decimal places (HALF_UP)
     */
    public static BigDecimal calculateFoir(BigDecimal existingMonthlyObligations,
                                           BigDecimal roundedEmi,
                                           BigDecimal monthlyNetIncome) {
        if (existingMonthlyObligations == null || existingMonthlyObligations.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Existing monthly obligations cannot be negative.");
        }
        if (roundedEmi == null || roundedEmi.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Proposed EMI cannot be negative.");
        }
        if (monthlyNetIncome == null || monthlyNetIncome.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Monthly net income must be greater than zero.");
        }

        BigDecimal totalMonthlyObligations = existingMonthlyObligations.add(roundedEmi);
        return totalMonthlyObligations
                .divide(monthlyNetIncome, CALC_PRECISION)
                .multiply(HUNDRED, CALC_PRECISION)
                .setScale(2, RoundingMode.HALF_UP);
    }
}
