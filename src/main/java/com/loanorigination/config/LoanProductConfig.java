package com.loanorigination.config;

import com.loanorigination.model.LoanProduct;
import com.loanorigination.model.ProductRule;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;

/**
 * Central configuration class for loan product limits, interest rates,
 * and common eligibility thresholds. Update values here to adjust business rules.
 */
public final class LoanProductConfig {

    public static final int MIN_APPLICANT_AGE = 21;
    public static final int MAX_APPLICANT_AGE = 60;
    public static final BigDecimal MAX_FOIR_PERCENTAGE = new BigDecimal("50.00");

    private static final Map<LoanProduct, ProductRule> PRODUCT_RULES = new EnumMap<>(LoanProduct.class);

    static {
        // PERSONAL loan rules
        PRODUCT_RULES.put(LoanProduct.PERSONAL, new ProductRule(
                LoanProduct.PERSONAL,
                new BigDecimal("50000.00"),
                new BigDecimal("500000.00"),
                12,
                60,
                new BigDecimal("20000.00"),
                new BigDecimal("12.00")
        ));

        // EDUCATION loan rules
        PRODUCT_RULES.put(LoanProduct.EDUCATION, new ProductRule(
                LoanProduct.EDUCATION,
                new BigDecimal("100000.00"),
                new BigDecimal("1000000.00"),
                12,
                84,
                new BigDecimal("15000.00"),
                new BigDecimal("10.00")
        ));
    }

    private LoanProductConfig() {
        // Utility class
    }

    /**
     * Returns the configured rules for the given loan product.
     */
    public static ProductRule getRule(LoanProduct product) {
        if (product == null) {
            throw new IllegalArgumentException("Loan product cannot be null.");
        }
        ProductRule rule = PRODUCT_RULES.get(product);
        if (rule == null) {
            throw new IllegalArgumentException("No configuration found for product: " + product);
        }
        return rule;
    }
}
