package com.loanorigination.service;

import com.loanorigination.model.Customer;
import com.loanorigination.model.EligibilityResult;
import com.loanorigination.model.LoanApplication;
import com.loanorigination.model.LoanProduct;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EligibilityServiceTest {

    private final EligibilityService eligibilityService = new EligibilityService();
    private final LocalDate evalDate = LocalDate.of(2026, 12, 18);

    @Test
    void evaluate_validPersonalLoan_isEligible() {
        Customer customer = new Customer("Aarav Sharma", LocalDate.of(1995, 4, 12), "9876543210");
        LoanApplication app = buildApplication(
                LoanProduct.PERSONAL,
                new BigDecimal("200000.00"),
                36,
                new BigDecimal("50000.00"),
                new BigDecimal("5000.00"),
                new BigDecimal("12.00")
        );

        EligibilityResult result = eligibilityService.evaluate(customer, app, evalDate);

        assertTrue(result.isEligible());
        assertEquals(new BigDecimal("6642.86"), result.getProposedEmi());
        assertEquals(new BigDecimal("23.29"), result.getFoirPercentage());
        assertTrue(result.getFailedReasons().isEmpty());
    }

    @Test
    void evaluate_ageBoundaries_accepts21And60Rejects20And61() {
        LoanApplication app = buildApplication(
                LoanProduct.EDUCATION,
                new BigDecimal("300000.00"),
                60,
                new BigDecimal("30000.00"),
                new BigDecimal("2000.00"),
                new BigDecimal("10.00")
        );

        Customer age21 = new Customer("Test 21", LocalDate.of(2005, 12, 18), "9876543210");
        Customer age60 = new Customer("Test 60", LocalDate.of(1966, 12, 18), "9876543211");
        Customer age20 = new Customer("Test 20", LocalDate.of(2005, 12, 19), "9876543212");
        Customer age61 = new Customer("Test 61", LocalDate.of(1965, 12, 18), "9876543213");

        assertTrue(eligibilityService.evaluate(age21, app, evalDate).isEligible());
        assertTrue(eligibilityService.evaluate(age60, app, evalDate).isEligible());
        assertFalse(eligibilityService.evaluate(age20, app, evalDate).isEligible());
        assertFalse(eligibilityService.evaluate(age61, app, evalDate).isEligible());
    }

    @Test
    void evaluate_multipleRuleFailures_collectsAllFailedReasons() {
        Customer underageCustomer = new Customer("Young Applicant", LocalDate.of(2007, 6, 15), "9876543213");
        LoanApplication invalidApp = buildApplication(
                LoanProduct.PERSONAL,
                new BigDecimal("30000.00"),  // below min 50,000
                72,                          // above max 60
                new BigDecimal("15000.00"),  // below min 20,000
                new BigDecimal("10000.00"),  // causes FOIR > 50%
                new BigDecimal("12.00")
        );

        EligibilityResult result = eligibilityService.evaluate(underageCustomer, invalidApp, evalDate);

        assertFalse(result.isEligible());
        assertNotNull(result.getProposedEmi());
        assertNotNull(result.getFoirPercentage());
        // Age + Amount + Tenure + Min Income + FOIR = 5 distinct rule failures
        assertEquals(5, result.getFailedReasons().size());
    }

    private LoanApplication buildApplication(LoanProduct product,
                                             BigDecimal amount,
                                             int tenure,
                                             BigDecimal netIncome,
                                             BigDecimal obligations,
                                             BigDecimal rate) {
        LoanApplication app = new LoanApplication();
        app.setProduct(product);
        app.setRequestedAmount(amount);
        app.setTenureMonths(tenure);
        app.setMonthlyNetIncome(netIncome);
        app.setExistingMonthlyObligations(obligations);
        app.setAnnualInterestRate(rate);
        return app;
    }
}
