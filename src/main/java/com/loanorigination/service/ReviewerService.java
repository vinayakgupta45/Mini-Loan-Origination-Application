package com.loanorigination.service;

import com.loanorigination.config.DatabaseConfig;
import com.loanorigination.dao.ApplicationHistoryDao;
import com.loanorigination.dao.LoanApplicationDao;
import com.loanorigination.model.ApplicationHistory;
import com.loanorigination.model.ApplicationStatus;
import com.loanorigination.model.LoanApplication;
import com.loanorigination.model.PendingReviewDto;
import com.loanorigination.utility.InputValidator;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Business service for credit reviewer approval and rejection of UNDER_REVIEW applications.
 */
public class ReviewerService {

    private final LoanApplicationDao loanApplicationDao;
    private final ApplicationHistoryDao historyDao;

    public ReviewerService() {
        this(new LoanApplicationDao(), new ApplicationHistoryDao());
    }

    public ReviewerService(LoanApplicationDao loanApplicationDao, ApplicationHistoryDao historyDao) {
        this.loanApplicationDao = loanApplicationDao;
        this.historyDao = historyDao;
    }

    public List<PendingReviewDto> getPendingReviews() throws SQLException {
        return loanApplicationDao.findPendingReviewsWithCustomer();
    }

    /**
     * Approves an UNDER_REVIEW application and moves it to APPROVED.
     */
    public LoanApplication approveApplication(long applicationId, String reviewerCode, String remarks)
            throws SQLException {
        String effectiveReason = InputValidator.isNotBlank(remarks)
                ? remarks.trim()
                : "Approved after credit review.";
        return decide(applicationId, reviewerCode, true, effectiveReason);
    }

    /**
     * Rejects an UNDER_REVIEW application and moves it to REJECTED.
     * Rejection reason is mandatory.
     */
    public LoanApplication rejectApplication(long applicationId, String reviewerCode, String rejectionReason)
            throws SQLException {
        if (!InputValidator.isNotBlank(rejectionReason)) {
            throw new IllegalArgumentException("Rejection reason is mandatory when rejecting an application.");
        }
        return decide(applicationId, reviewerCode, false, rejectionReason.trim());
    }

    private LoanApplication decide(long applicationId,
                                   String reviewerCode,
                                   boolean approve,
                                   String reason) throws SQLException {
        if (!InputValidator.isNotBlank(reviewerCode)) {
            throw new IllegalArgumentException("Reviewer code cannot be empty.");
        }

        LoanApplication app = loanApplicationDao.findById(applicationId)
                .orElseThrow(() -> new IllegalArgumentException("Loan application not found with ID: " + applicationId));

        if (app.getApplicationStatus() != ApplicationStatus.UNDER_REVIEW) {
            throw new IllegalStateException(
                    "Invalid status transition: only UNDER_REVIEW applications can be approved or rejected. "
                            + "Current status is " + app.getApplicationStatus() + ".");
        }

        String normalizedCode = reviewerCode.trim().toUpperCase();
        ApplicationStatus newStatus = approve ? ApplicationStatus.APPROVED : ApplicationStatus.REJECTED;
        LocalDateTime now = LocalDateTime.now();

        app.setApplicationStatus(newStatus);
        app.setReviewerCode(normalizedCode);
        app.setReviewerName(normalizedCode);
        app.setReviewedDate(now);
        app.setDecisionReason(reason);

        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                loanApplicationDao.updateReviewerDecision(conn, app);

                ApplicationHistory history = new ApplicationHistory(
                        app.getApplicationId(),
                        approve ? "APPROVED" : "REJECTED",
                        ApplicationStatus.UNDER_REVIEW.name(),
                        newStatus.name(),
                        reason,
                        normalizedCode
                );
                historyDao.insert(conn, history);

                conn.commit();
                return loanApplicationDao.findById(app.getApplicationId()).orElse(app);
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }
}
