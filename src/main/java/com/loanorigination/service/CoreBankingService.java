package com.loanorigination.service;

import com.loanorigination.config.DatabaseConfig;
import com.loanorigination.dao.ApplicationHistoryDao;
import com.loanorigination.dao.CoreBankingDao;
import com.loanorigination.dao.LoanApplicationDao;
import com.loanorigination.dao.UtilityRunDao;
import com.loanorigination.model.ApplicationHistory;
import com.loanorigination.model.ApplicationStatus;
import com.loanorigination.model.CoreBankingRecord;
import com.loanorigination.model.UtilityRun;
import com.loanorigination.utility.InputValidator;
import com.loanorigination.utility.ReferenceGenerator;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Pushes DISBURSED loan applications (with customer and disbursement details) into NG_CORE_BANKING.
 * Supports retries after failures, prevents duplicates, and moves applications to EXIT only on success.
 */
public class CoreBankingService {

    public static final String UTILITY_NAME = "CORE_BANKING_PUSH";
    private static final String ACTION_BY = "CORE_BANKING_JOB";

    /**
     * Abstraction representing the external/core banking push step.
     * Can be replaced in tests to simulate transient failures and verify retries.
     */
    @FunctionalInterface
    public interface CoreBankingGateway {
        void send(CoreBankingRecord record) throws Exception;
    }

    private final CoreBankingDao coreBankingDao;
    private final LoanApplicationDao loanApplicationDao;
    private final ApplicationHistoryDao historyDao;
    private final UtilityRunDao utilityRunDao;
    private final CoreBankingGateway gateway;

    public CoreBankingService() {
        this(new CoreBankingDao(), new LoanApplicationDao(), new ApplicationHistoryDao(),
                new UtilityRunDao(), CoreBankingService::defaultGatewayValidation);
    }

    public CoreBankingService(CoreBankingGateway gateway) {
        this(new CoreBankingDao(), new LoanApplicationDao(), new ApplicationHistoryDao(),
                new UtilityRunDao(), gateway);
    }

    public CoreBankingService(CoreBankingDao coreBankingDao,
                              LoanApplicationDao loanApplicationDao,
                              ApplicationHistoryDao historyDao,
                              UtilityRunDao utilityRunDao,
                              CoreBankingGateway gateway) {
        this.coreBankingDao = coreBankingDao;
        this.loanApplicationDao = loanApplicationDao;
        this.historyDao = historyDao;
        this.utilityRunDao = utilityRunDao;
        this.gateway = gateway;
    }

    public List<CoreBankingRecord> getAllCoreBankingRecords() throws SQLException {
        return coreBankingDao.findAll();
    }

    public List<CoreBankingRecord> getPendingOrFailedCandidates() throws SQLException {
        return coreBankingDao.findPushCandidates();
    }

    /**
     * Finds DISBURSED applications (new or previously FAILED) and pushes them to NG_CORE_BANKING.
     */
    public UtilityRun pushDisbursedApplications() throws SQLException {
        LocalDateTime startedAt = LocalDateTime.now();
        UtilityRun run = new UtilityRun();
        run.setUtilityName(UTILITY_NAME);
        run.setStartedAt(startedAt);

        List<CoreBankingRecord> candidates = coreBankingDao.findPushCandidates();
        int succeeded = 0;
        int failed = 0;

        for (CoreBankingRecord candidate : candidates) {
            if (pushSingleCandidate(candidate)) {
                succeeded++;
            } else {
                failed++;
            }
        }

        run.setRunStatus(failed == 0 ? "SUCCESS" : "PARTIAL_FAILURE");
        run.setRecordsProcessed(candidates.size());
        run.setRecordsSucceeded(succeeded);
        run.setRecordsFailed(failed);
        run.setCompletedAt(LocalDateTime.now());
        run.setSummary(String.format(
                "Processed %d disbursed application(s): %d pushed to EXIT, %d failed (eligible for retry).",
                candidates.size(), succeeded, failed));

        return utilityRunDao.insert(run);
    }

    private boolean pushSingleCandidate(CoreBankingRecord record) throws SQLException {
        if (!InputValidator.isNotBlank(record.getLoanAccountNumber())) {
            record.setLoanAccountNumber(ReferenceGenerator.generateLoanAccountNumber());
        }

        LocalDateTime attemptTime = LocalDateTime.now();
        record.setRetryCount(record.getRetryCount() + 1);
        record.setLastAttemptAt(attemptTime);

        String failureReason = null;
        try {
            gateway.send(record);
        } catch (Exception ex) {
            failureReason = InputValidator.isNotBlank(ex.getMessage())
                    ? ex.getMessage()
                    : ex.getClass().getSimpleName();
        }

        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                if (failureReason == null) {
                    record.setPushStatus("SUCCESS");
                    record.setAccountStatus("ACTIVE");
                    record.setSyncedAt(attemptTime);
                    record.setErrorMessage(null);

                    coreBankingDao.saveOrUpdateAttempt(conn, record);
                    loanApplicationDao.updateStatus(
                            conn, record.getApplicationId(), ApplicationStatus.DISBURSED, ApplicationStatus.EXIT);

                    ApplicationHistory history = new ApplicationHistory(
                            record.getApplicationId(),
                            "CORE_BANKING_PUSHED",
                            ApplicationStatus.DISBURSED.name(),
                            ApplicationStatus.EXIT.name(),
                            "Pushed to NG_CORE_BANKING (Loan A/C: " + record.getLoanAccountNumber()
                                    + ", Disb Ref: " + record.getDisbursementReference() + ").",
                            ACTION_BY
                    );
                    historyDao.insert(conn, history);

                    conn.commit();
                    return true;
                } else {
                    record.setPushStatus("FAILED");
                    record.setAccountStatus("PENDING_SYNC");
                    record.setSyncedAt(null);
                    record.setErrorMessage(failureReason);

                    coreBankingDao.saveOrUpdateAttempt(conn, record);

                    ApplicationHistory history = new ApplicationHistory(
                            record.getApplicationId(),
                            "CORE_BANKING_PUSH_FAILED",
                            ApplicationStatus.DISBURSED.name(),
                            ApplicationStatus.DISBURSED.name(),
                            "Core Banking push failed (attempt " + record.getRetryCount() + "): " + failureReason,
                            ACTION_BY
                    );
                    historyDao.insert(conn, history);

                    conn.commit();
                    return false;
                }
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    private static void defaultGatewayValidation(CoreBankingRecord record) {
        if (!InputValidator.isNotBlank(record.getCustomerName())
                || !InputValidator.isValidMobileNumber(record.getMobileNumber())) {
            throw new IllegalStateException("Missing or invalid customer details for Core Banking push.");
        }
        if (!InputValidator.isNotBlank(record.getDisbursementReference())
                || record.getDisbursedAmount() == null
                || record.getDisbursedAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("Missing or invalid disbursement details for Core Banking push.");
        }
    }
}
