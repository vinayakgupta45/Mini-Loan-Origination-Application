package com.loanorigination.model;

/**
 * Lifecycle statuses of a loan application.
 */
public enum ApplicationStatus {
    DRAFT,
    UNDER_REVIEW,
    APPROVED,
    REJECTED,
    DISBURSED,
    EXIT;

    /**
     * Active statuses prevent creating another application for the same customer and product.
     */
    public boolean isActive() {
        return this == DRAFT || this == UNDER_REVIEW || this == APPROVED;
    }

    /**
     * Financial details can only be modified while the application is in DRAFT status.
     */
    public boolean isEditable() {
        return this == DRAFT;
    }
}
