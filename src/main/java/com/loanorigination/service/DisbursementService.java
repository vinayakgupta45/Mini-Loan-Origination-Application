package com.loanorigination.service;

import com.loanorigination.config.DatabaseConfig;
import com.loanorigination.dao.ApplicationHistoryDao;
import com.loanorigination.dao.DisbursementDao;
import com.loanorigination.dao.LoanApplicationDao;
import com.loanorigination.model.ApplicationHistory;
import com.loanorigination.model.ApplicationStatus;
import com.loanorigination.model.Disbursement;
import com.loanorigination.model.LoanApplication;
import com.loanorigination.utility.InputValidator;
import com.loanorigination.utility.ReferenceGenerator;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Business service for disbursing APPROVED loan applications using JDBC transactions.
 */
public class DisbursementService {

    private final LoanApplicationDao loanApplicationDao;
    private final DisbursementDao disbursementDao;
    private final ApplicationHistoryDao historyDao;

    public DisbursementService() {
        this(new LoanApplicationDao(), new DisbursementDao(), new ApplicationHistoryDao());
    }

    public DisbursementService(LoanApplicationDao loanApplicationDao,
                               DisbursementDao disbursementDao,
                               ApplicationHistoryDao historyDao) {
        this.loanApplicationDao = loanApplicationDao;
        this.disbursementDao = disbursementDao;
        this.historyDao = historyDao;
    }

    public List<LoanApplication> getApprovedApplications() throws SQLException {
        return loanApplicationDao.findByStatus(ApplicationStatus.APPROVED);
    }

    public Optional<Disbursement> findByApplicationId(long applicationId) throws SQLException {
        return disbursementDao.findByApplicationId(applicationId);
    }

    /**
     * Disburses the full approved amount for an APPROVED application inside a JDBC transaction.
     */
    public Disbursement disburseLoan(long applicationId,
                                     String accountNumber,
                                     String ifscCode,
                                     String disbursedBy,
                                     String remarks) throws SQLException {
        if (!InputValidator.isNotBlank(accountNumber)) {
            throw new IllegalArgumentException("Beneficiary account number is required.");
        }
        if (!InputValidator.isNotBlank(ifscCode)) {
            throw new IllegalArgumentException("IFSC code is required.");
        }
        String operator = InputValidator.isNotBlank(disbursedBy) ? disbursedBy.trim() : "CONSOLE_USER";

        LoanApplication app = loanApplicationDao.findById(applicationId)
                .orElseThrow(() -> new IllegalArgumentException("Loan application not found with ID: " + applicationId));

        if (app.getApplicationStatus() != ApplicationStatus.APPROVED) {
            throw new IllegalStateException(
                    "Only APPROVED applications can be disbursed. Current status is "
                            + app.getApplicationStatus() + ".");
        }

        if (disbursementDao.existsByApplicationId(applicationId)) {
            throw new IllegalStateException(
                    "Duplicate disbursement prevented: application " + app.getApplicationNumber()
                            + " has already been disbursed.");
        }

        BigDecimal fullApprovedAmount = app.getRequestedAmount();
        String disbursementReference = ReferenceGenerator.generateDisbursementReference();
        String effectiveRemarks = InputValidator.isNotBlank(remarks)
                ? remarks.trim()
                : "Full approved amount disbursed.";

        Disbursement disbursement = new Disbursement();
        disbursement.setApplicationId(applicationId);
        disbursement.setDisbursementReference(disbursementReference);
        disbursement.setDisbursedAmount(fullApprovedAmount);
        disbursement.setAccountNumber(accountNumber.trim());
        disbursement.setIfscCode(ifscCode.trim().toUpperCase());
        disbursement.setDisbursementStatus("DISBURSED");
        disbursement.setDisbursedBy(operator);
        disbursement.setRemarks(effectiveRemarks);

        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Disbursement saved = disbursementDao.insert(conn, disbursement);
                loanApplicationDao.updateStatus(conn, applicationId, ApplicationStatus.APPROVED, ApplicationStatus.DISBURSED);

                String historyRemarks = String.format(
                        "Disbursed full amount Rs. %s (Ref: %s, Account: %s, IFSC: %s).",
                        fullApprovedAmount, disbursementReference,
                        disbursement.getAccountNumber(), disbursement.getIfscCode());

                ApplicationHistory history = new ApplicationHistory(
                        applicationId,
                        "DISBURSED",
                        ApplicationStatus.APPROVED.name(),
                        ApplicationStatus.DISBURSED.name(),
                        historyRemarks,
                        operator
                );
                historyDao.insert(conn, history);

                conn.commit();
                return disbursementDao.findByApplicationId(applicationId).orElse(saved);
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }
}
