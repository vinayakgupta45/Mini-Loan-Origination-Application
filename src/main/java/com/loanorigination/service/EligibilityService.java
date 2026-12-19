package com.loanorigination.service;

import com.loanorigination.config.LoanProductConfig;
import com.loanorigination.model.Customer;
import com.loanorigination.model.EligibilityResult;
import com.loanorigination.model.LoanApplication;
import com.loanorigination.model.ProductRule;
import com.loanorigination.utility.FinancialCalculator;
import com.loanorigination.utility.InputValidator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Evaluates all customer, product, and FOIR eligibility conditions for a loan application.
 * Collects every failed rule rather than stopping at the first failure.
 */
public class EligibilityService {

    public EligibilityResult evaluate(Customer customer, LoanApplication application) {
        return evaluate(customer, application, LocalDate.now());
    }

    public EligibilityResult evaluate(Customer customer,
                                      LoanApplication application,
                                      LocalDate evaluationDate) {
        if (application == null) {
            throw new IllegalArgumentException("Loan application cannot be null.");
        }
        if (evaluationDate == null) {
            throw new IllegalArgumentException("Evaluation date cannot be null.");
        }

        List<String> failedReasons = new ArrayList<>();

        // 1. Validate customer rules
        validateCustomer(customer, evaluationDate, failedReasons);

        // 2. Validate product limits (amount, tenure, income, obligations)
        ProductRule rule = LoanProductConfig.getRule(application.getProduct());
        validateProductAndFinancialRules(application, rule, failedReasons);

        // 3. Calculate EMI when principal, rate, and tenure are valid
        BigDecimal proposedEmi = calculateProposedEmiIfPossible(application, rule);

        // 4. Calculate FOIR and validate <= 50%
        BigDecimal foirPercentage = calculateFoirAndCheckLimit(application, proposedEmi, failedReasons);

        boolean eligible = failedReasons.isEmpty();
        return new EligibilityResult(eligible, proposedEmi, foirPercentage, failedReasons);
    }

    private void validateCustomer(Customer customer, LocalDate evaluationDate, List<String> failedReasons) {
        if (customer == null) {
            failedReasons.add("Customer record does not exist.");
            return;
        }

        if (!InputValidator.isNotBlank(customer.getCustomerName())) {
            failedReasons.add("Customer name is missing.");
        }

        if (!InputValidator.isValidMobileNumber(customer.getMobileNumber())) {
            failedReasons.add("Customer mobile number must contain exactly 10 digits.");
        }

        LocalDate dob = customer.getDateOfBirth();
        if (!InputValidator.isDateOfBirthValid(dob, evaluationDate)) {
            failedReasons.add("Customer date of birth cannot be null or in the future.");
        } else {
            int age = InputValidator.calculateCompletedYears(dob, evaluationDate);
            if (age < LoanProductConfig.MIN_APPLICANT_AGE || age > LoanProductConfig.MAX_APPLICANT_AGE) {
                failedReasons.add(String.format(
                        "Customer age (%d years) must be between %d and %d completed years at submission.",
                        age, LoanProductConfig.MIN_APPLICANT_AGE, LoanProductConfig.MAX_APPLICANT_AGE));
            }
        }
    }

    private void validateProductAndFinancialRules(LoanApplication application,
                                                  ProductRule rule,
                                                  List<String> failedReasons) {
        BigDecimal requestedAmount = application.getRequestedAmount();
        if (requestedAmount == null
                || requestedAmount.compareTo(rule.getMinAmount()) < 0
                || requestedAmount.compareTo(rule.getMaxAmount()) > 0) {
            failedReasons.add(String.format(
                    "Requested amount (%s) for %s loan must be between Rs. %s and Rs. %s.",
                    requestedAmount, rule.getProduct(), rule.getMinAmount(), rule.getMaxAmount()));
        }

        int tenure = application.getTenureMonths();
        if (tenure < rule.getMinTenureMonths() || tenure > rule.getMaxTenureMonths()) {
            failedReasons.add(String.format(
                    "Tenure (%d months) for %s loan must be between %d and %d months.",
                    tenure, rule.getProduct(), rule.getMinTenureMonths(), rule.getMaxTenureMonths()));
        }

        BigDecimal netIncome = application.getMonthlyNetIncome();
        if (netIncome == null || netIncome.compareTo(rule.getMinMonthlyNetIncome()) < 0) {
            failedReasons.add(String.format(
                    "Monthly net income (%s) for %s loan must be at least Rs. %s.",
                    netIncome, rule.getProduct(), rule.getMinMonthlyNetIncome()));
        }

        BigDecimal obligations = application.getExistingMonthlyObligations();
        if (obligations == null || obligations.compareTo(BigDecimal.ZERO) < 0) {
            failedReasons.add("Existing monthly obligations cannot be negative.");
        }
    }

    private BigDecimal calculateProposedEmiIfPossible(LoanApplication application, ProductRule rule) {
        BigDecimal principal = application.getRequestedAmount();
        int tenure = application.getTenureMonths();
        BigDecimal rate = application.getAnnualInterestRate() != null
                ? application.getAnnualInterestRate()
                : rule.getAnnualInterestRate();

        if (principal != null && principal.compareTo(BigDecimal.ZERO) > 0
                && tenure > 0
                && rate != null && rate.compareTo(BigDecimal.ZERO) >= 0) {
            return FinancialCalculator.calculateEmi(principal, rate, tenure);
        }
        return null;
    }

    private BigDecimal calculateFoirAndCheckLimit(LoanApplication application,
                                                   BigDecimal proposedEmi,
                                                   List<String> failedReasons) {
        BigDecimal obligations = application.getExistingMonthlyObligations();
        BigDecimal netIncome = application.getMonthlyNetIncome();

        if (proposedEmi == null
                || obligations == null || obligations.compareTo(BigDecimal.ZERO) < 0
                || netIncome == null || netIncome.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }

        BigDecimal foir = FinancialCalculator.calculateFoir(obligations, proposedEmi, netIncome);
        if (foir.compareTo(LoanProductConfig.MAX_FOIR_PERCENTAGE) > 0) {
            failedReasons.add(String.format(
                    "FOIR (%.2f%%) exceeds maximum allowed limit of %.2f%%.",
                    foir, LoanProductConfig.MAX_FOIR_PERCENTAGE));
        }
        return foir;
    }
}
