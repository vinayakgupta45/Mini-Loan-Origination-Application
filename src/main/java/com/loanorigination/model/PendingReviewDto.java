package com.loanorigination.model;

import java.time.LocalDateTime;

/**
 * Joined view of an application in UNDER_REVIEW along with customer details
 * and overdue status for reviewer queue and overdue utility processing.
 */
public class PendingReviewDto {
    private final LoanApplication application;
    private final Customer customer;
    private final long daysPending;
    private final boolean overdue;

    public PendingReviewDto(LoanApplication application,
                            Customer customer,
                            long daysPending,
                            boolean overdue) {
        this.application = application;
        this.customer = customer;
        this.daysPending = daysPending;
        this.overdue = overdue;
    }

    public LoanApplication getApplication() {
        return application;
    }

    public Customer getCustomer() {
        return customer;
    }

    public long getDaysPending() {
        return daysPending;
    }

    public boolean isOverdue() {
        return overdue;
    }

    public LocalDateTime getReferenceSubmissionDate() {
        return application.getSubmissionDate() != null
                ? application.getSubmissionDate()
                : application.getCreatedDate();
    }
}
