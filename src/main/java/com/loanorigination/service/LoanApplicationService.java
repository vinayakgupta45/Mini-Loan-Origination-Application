package com.loanorigination.service;

import com.loanorigination.config.DatabaseConfig;
import com.loanorigination.config.LoanProductConfig;
import com.loanorigination.dao.ApplicationHistoryDao;
import com.loanorigination.dao.CustomerDao;
import com.loanorigination.dao.LoanApplicationDao;
import com.loanorigination.model.ApplicationHistory;
import com.loanorigination.model.ApplicationStatus;
import com.loanorigination.model.Customer;
import com.loanorigination.model.EligibilityResult;
import com.loanorigination.model.LoanApplication;
import com.loanorigination.model.LoanProduct;
import com.loanorigination.model.ProductRule;
import com.loanorigination.utility.ApplicationNumberGenerator;
import com.loanorigination.utility.InputValidator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Business service for creating, editing, viewing, searching, and submitting loan applications.
 */
public class LoanApplicationService {

    private static final String DEFAULT_ACTION_BY = "CONSOLE_USER";
    private static final String SYSTEM_REVIEWER = "SYSTEM";

    private final CustomerDao customerDao;
    private final LoanApplicationDao loanApplicationDao;
    private final ApplicationHistoryDao historyDao;
    private final EligibilityService eligibilityService;

    public LoanApplicationService() {
        this(new CustomerDao(), new LoanApplicationDao(), new ApplicationHistoryDao(), new EligibilityService());
    }

    public LoanApplicationService(CustomerDao customerDao,
                                  LoanApplicationDao loanApplicationDao,
                                  ApplicationHistoryDao historyDao,
                                  EligibilityService eligibilityService) {
        this.customerDao = customerDao;
        this.loanApplicationDao = loanApplicationDao;
        this.historyDao = historyDao;
        this.eligibilityService = eligibilityService;
    }

    /**
     * Creates a new loan application in DRAFT status and logs CREATED in APPLICATION_HISTORY.
     */
    public LoanApplication createDraftApplication(long customerId,
                                                  LoanProduct product,
                                                  String branchCode,
                                                  String branchName,
                                                  BigDecimal requestedAmount,
                                                  int tenureMonths,
                                                  BigDecimal monthlyNetIncome,
                                                  BigDecimal existingMonthlyObligations) throws SQLException {
        if (product == null) {
            throw new IllegalArgumentException("Loan product is required.");
        }
        if (!InputValidator.isNotBlank(branchCode) || !InputValidator.isNotBlank(branchName)) {
            throw new IllegalArgumentException("Branch code and branch name are required.");
        }
        validateFinancialInputs(requestedAmount, tenureMonths, monthlyNetIncome, existingMonthlyObligations);

        Customer customer = customerDao.findById(customerId)
                .orElseThrow(() -> new IllegalArgumentException("Customer not found with ID: " + customerId));

        if (loanApplicationDao.hasActiveApplicationForCustomerAndProduct(customer.getCustomerId(), product)) {
            throw new IllegalStateException(
                    "Customer already has an active application (DRAFT, UNDER_REVIEW, or APPROVED) for "
                            + product + " loan.");
        }

        ProductRule rule = LoanProductConfig.getRule(product);

        LoanApplication app = new LoanApplication();
        app.setApplicationNumber(ApplicationNumberGenerator.generate());
        app.setCustomerId(customer.getCustomerId());
        app.setProduct(product);
        app.setBranchCode(branchCode.trim().toUpperCase());
        app.setBranchName(branchName.trim());
        app.setRequestedAmount(requestedAmount.setScale(2, RoundingMode.HALF_UP));
        app.setTenureMonths(tenureMonths);
        app.setMonthlyNetIncome(monthlyNetIncome.setScale(2, RoundingMode.HALF_UP));
        app.setExistingMonthlyObligations(existingMonthlyObligations.setScale(2, RoundingMode.HALF_UP));
        app.setAnnualInterestRate(rule.getAnnualInterestRate());
        app.setApplicationStatus(ApplicationStatus.DRAFT);

        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                LoanApplication saved = loanApplicationDao.insert(conn, app);

                ApplicationHistory history = new ApplicationHistory(
                        saved.getApplicationId(),
                        "CREATED",
                        null,
                        ApplicationStatus.DRAFT.name(),
                        "Draft " + product + " loan application created for customer ID " + customerId + ".",
                        DEFAULT_ACTION_BY
                );
                historyDao.insert(conn, history);

                conn.commit();
                return loanApplicationDao.findById(saved.getApplicationId()).orElse(saved);
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    /**
     * Updates financial details of a loan application only if it is currently in DRAFT status.
     */
    public LoanApplication editDraftFinancialDetails(long applicationId,
                                                     BigDecimal requestedAmount,
                                                     int tenureMonths,
                                                     BigDecimal monthlyNetIncome,
                                                     BigDecimal existingMonthlyObligations) throws SQLException {
        validateFinancialInputs(requestedAmount, tenureMonths, monthlyNetIncome, existingMonthlyObligations);

        LoanApplication existing = loanApplicationDao.findById(applicationId)
                .orElseThrow(() -> new IllegalArgumentException("Loan application not found with ID: " + applicationId));

        if (!existing.getApplicationStatus().isEditable()) {
            throw new IllegalStateException(
                    "Only DRAFT applications can be edited. Current status is " + existing.getApplicationStatus());
        }

        existing.setRequestedAmount(requestedAmount.setScale(2, RoundingMode.HALF_UP));
        existing.setTenureMonths(tenureMonths);
        existing.setMonthlyNetIncome(monthlyNetIncome.setScale(2, RoundingMode.HALF_UP));
        existing.setExistingMonthlyObligations(existingMonthlyObligations.setScale(2, RoundingMode.HALF_UP));

        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                loanApplicationDao.updateDraftFinancialDetails(conn, existing);

                String remarks = String.format(
                        "Updated DRAFT financial details: Amount=%s, Tenure=%d months, NetIncome=%s, Obligations=%s",
                        existing.getRequestedAmount(), existing.getTenureMonths(),
                        existing.getMonthlyNetIncome(), existing.getExistingMonthlyObligations());

                ApplicationHistory history = new ApplicationHistory(
                        existing.getApplicationId(),
                        "UPDATED",
                        ApplicationStatus.DRAFT.name(),
                        ApplicationStatus.DRAFT.name(),
                        remarks,
                        DEFAULT_ACTION_BY
                );
                historyDao.insert(conn, history);

                conn.commit();
                return loanApplicationDao.findById(existing.getApplicationId()).orElse(existing);
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    /**
     * Submits a DRAFT application:
     * validates customer & product rules, computes EMI & FOIR, saves assessment,
     * transitions to UNDER_REVIEW (if eligible) or REJECTED (if ineligible),
     * and logs the action in APPLICATION_HISTORY.
     */
    public LoanApplication submitApplication(long applicationId) throws SQLException {
        LoanApplication app = loanApplicationDao.findById(applicationId)
                .orElseThrow(() -> new IllegalArgumentException("Loan application not found with ID: " + applicationId));

        if (app.getApplicationStatus() != ApplicationStatus.DRAFT) {
            throw new IllegalStateException(
                    "Only DRAFT applications can be submitted. Current status is " + app.getApplicationStatus());
        }

        Customer customer = customerDao.findById(app.getCustomerId())
                .orElseThrow(() -> new IllegalStateException("Associated customer not found with ID: " + app.getCustomerId()));

        EligibilityResult result = eligibilityService.evaluate(customer, app);

        LocalDateTime now = LocalDateTime.now();
        app.setProposedEmi(result.getProposedEmi());
        app.setFoirPercentage(result.getFoirPercentage());
        app.setEligibilityResult(result.getResultLabel());
        app.setEligibilityReasons(result.getReasonsSummary());
        app.setSubmissionDate(now);

        if (result.isEligible()) {
            app.setApplicationStatus(ApplicationStatus.UNDER_REVIEW);
            app.setReviewerName(null);
            app.setReviewedDate(null);
            app.setDecisionReason(null);
        } else {
            app.setApplicationStatus(ApplicationStatus.REJECTED);
            app.setReviewerName(SYSTEM_REVIEWER);
            app.setReviewedDate(now);
            app.setDecisionReason("Rejected during submission: " + result.getReasonsSummary());
        }

        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                loanApplicationDao.updateSubmissionAssessment(conn, app);

                String historyRemarks = result.isEligible()
                        ? String.format("Eligible: EMI=Rs. %s, FOIR=%s%%. Moved to UNDER_REVIEW.",
                                result.getProposedEmi(), result.getFoirPercentage())
                        : String.format("Ineligible: %s", result.getReasonsSummary());

                ApplicationHistory history = new ApplicationHistory(
                        app.getApplicationId(),
                        "SUBMITTED",
                        ApplicationStatus.DRAFT.name(),
                        app.getApplicationStatus().name(),
                        historyRemarks,
                        DEFAULT_ACTION_BY
                );
                historyDao.insert(conn, history);

                conn.commit();
                return loanApplicationDao.findById(app.getApplicationId()).orElse(app);
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    public Optional<LoanApplication> findById(long applicationId) throws SQLException {
        return loanApplicationDao.findById(applicationId);
    }

    public Optional<LoanApplication> findByApplicationNumber(String applicationNumber) throws SQLException {
        if (!InputValidator.isNotBlank(applicationNumber)) {
            throw new IllegalArgumentException("Application number cannot be empty.");
        }
        return loanApplicationDao.findByApplicationNumber(applicationNumber);
    }

    public List<LoanApplication> findByCustomerId(long customerId) throws SQLException {
        return loanApplicationDao.findByCustomerId(customerId);
    }

    public List<LoanApplication> findByStatus(ApplicationStatus status) throws SQLException {
        if (status == null) {
            throw new IllegalArgumentException("Application status cannot be null.");
        }
        return loanApplicationDao.findByStatus(status);
    }

    public List<LoanApplication> findByProduct(LoanProduct product) throws SQLException {
        if (product == null) {
            throw new IllegalArgumentException("Loan product cannot be null.");
        }
        return loanApplicationDao.findByProduct(product);
    }

    public List<LoanApplication> getAllApplications() throws SQLException {
        return loanApplicationDao.findAll();
    }

    public List<ApplicationHistory> getApplicationHistory(long applicationId) throws SQLException {
        if (loanApplicationDao.findById(applicationId).isEmpty()) {
            throw new IllegalArgumentException("Loan application not found with ID: " + applicationId);
        }
        return historyDao.findByApplicationId(applicationId);
    }

    public boolean hasActiveApplication(long customerId, LoanProduct product) throws SQLException {
        return loanApplicationDao.hasActiveApplicationForCustomerAndProduct(customerId, product);
    }

    private void validateFinancialInputs(BigDecimal requestedAmount,
                                         int tenureMonths,
                                         BigDecimal monthlyNetIncome,
                                         BigDecimal existingMonthlyObligations) {
        if (requestedAmount == null || requestedAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Requested loan amount must be greater than zero.");
        }
        if (tenureMonths <= 0) {
            throw new IllegalArgumentException("Tenure in months must be greater than zero.");
        }
        if (monthlyNetIncome == null || monthlyNetIncome.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Monthly net income must be greater than zero.");
        }
        if (existingMonthlyObligations == null || existingMonthlyObligations.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Existing monthly obligations cannot be negative.");
        }
    }
}
