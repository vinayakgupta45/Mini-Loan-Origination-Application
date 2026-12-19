package com.loanorigination.model;

import java.math.BigDecimal;

/**
 * Holds product-level limits and interest rate configuration.
 */
public class ProductRule {
    private final LoanProduct product;
    private final BigDecimal minAmount;
    private final BigDecimal maxAmount;
    private final int minTenureMonths;
    private final int maxTenureMonths;
    private final BigDecimal minMonthlyNetIncome;
    private final BigDecimal annualInterestRate;

    public ProductRule(LoanProduct product,
                       BigDecimal minAmount,
                       BigDecimal maxAmount,
                       int minTenureMonths,
                       int maxTenureMonths,
                       BigDecimal minMonthlyNetIncome,
                       BigDecimal annualInterestRate) {
        this.product = product;
        this.minAmount = minAmount;
        this.maxAmount = maxAmount;
        this.minTenureMonths = minTenureMonths;
        this.maxTenureMonths = maxTenureMonths;
        this.minMonthlyNetIncome = minMonthlyNetIncome;
        this.annualInterestRate = annualInterestRate;
    }

    public LoanProduct getProduct() {
        return product;
    }

    public BigDecimal getMinAmount() {
        return minAmount;
    }

    public BigDecimal getMaxAmount() {
        return maxAmount;
    }

    public int getMinTenureMonths() {
        return minTenureMonths;
    }

    public int getMaxTenureMonths() {
        return maxTenureMonths;
    }

    public BigDecimal getMinMonthlyNetIncome() {
        return minMonthlyNetIncome;
    }

    public BigDecimal getAnnualInterestRate() {
        return annualInterestRate;
    }
}
