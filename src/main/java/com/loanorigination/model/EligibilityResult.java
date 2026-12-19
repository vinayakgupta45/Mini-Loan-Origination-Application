package com.loanorigination.model;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

/**
 * Holds the outcome of evaluating an application's eligibility,
 * including calculated EMI, FOIR percentage, and all failed rule messages.
 */
public class EligibilityResult {
    private final boolean eligible;
    private final BigDecimal proposedEmi;
    private final BigDecimal foirPercentage;
    private final List<String> failedReasons;

    public EligibilityResult(boolean eligible,
                             BigDecimal proposedEmi,
                             BigDecimal foirPercentage,
                             List<String> failedReasons) {
        this.eligible = eligible;
        this.proposedEmi = proposedEmi;
        this.foirPercentage = foirPercentage;
        this.failedReasons = failedReasons == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(failedReasons);
    }

    public boolean isEligible() {
        return eligible;
    }

    public BigDecimal getProposedEmi() {
        return proposedEmi;
    }

    public BigDecimal getFoirPercentage() {
        return foirPercentage;
    }

    public List<String> getFailedReasons() {
        return failedReasons;
    }

    public String getResultLabel() {
        return eligible ? "ELIGIBLE" : "INELIGIBLE";
    }

    public String getReasonsSummary() {
        if (eligible) {
            return "All eligibility criteria passed.";
        }
        return String.join("; ", failedReasons);
    }
}
