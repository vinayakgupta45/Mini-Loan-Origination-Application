package com.loanorigination.model;

import java.time.LocalDateTime;

/**
 * Represents an audit log entry from the APPLICATION_HISTORY table.
 */
public class ApplicationHistory {
    private Long historyId;
    private Long applicationId;
    private String action;
    private String oldStatus;
    private String newStatus;
    private String remarks;
    private String actionBy;
    private LocalDateTime actionDate;

    public ApplicationHistory() {
    }

    public ApplicationHistory(Long applicationId,
                              String action,
                              String oldStatus,
                              String newStatus,
                              String remarks,
                              String actionBy) {
        this.applicationId = applicationId;
        this.action = action;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.remarks = remarks;
        this.actionBy = actionBy;
    }

    public Long getHistoryId() {
        return historyId;
    }

    public void setHistoryId(Long historyId) {
        this.historyId = historyId;
    }

    public Long getApplicationId() {
        return applicationId;
    }

    public void setApplicationId(Long applicationId) {
        this.applicationId = applicationId;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getOldStatus() {
        return oldStatus;
    }

    public void setOldStatus(String oldStatus) {
        this.oldStatus = oldStatus;
    }

    public String getNewStatus() {
        return newStatus;
    }

    public void setNewStatus(String newStatus) {
        this.newStatus = newStatus;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }

    public String getActionBy() {
        return actionBy;
    }

    public void setActionBy(String actionBy) {
        this.actionBy = actionBy;
    }

    public LocalDateTime getActionDate() {
        return actionDate;
    }

    public void setActionDate(LocalDateTime actionDate) {
        this.actionDate = actionDate;
    }
}
