package com.loanorigination.utility;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * Generates unique reference numbers for disbursements and core banking loan accounts.
 */
public final class ReferenceGenerator {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd");

    private ReferenceGenerator() {
        // Utility class
    }

    public static String generateDisbursementReference() {
        return buildReference("DISB");
    }

    public static String generateLoanAccountNumber() {
        return buildReference("LN");
    }

    private static String buildReference(String prefix) {
        String datePart = LocalDate.now().format(DATE_FORMATTER);
        String randomPart = UUID.randomUUID().toString()
                .replace("-", "")
                .substring(0, 6)
                .toUpperCase();
        return prefix + "-" + datePart + "-" + randomPart;
    }
}
