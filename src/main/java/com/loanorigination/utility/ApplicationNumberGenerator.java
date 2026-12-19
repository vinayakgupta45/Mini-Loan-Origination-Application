package com.loanorigination.utility;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * Generates unique, human-readable loan application numbers.
 * Example format: APP-20261218-4F9A2C
 */
public final class ApplicationNumberGenerator {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd");

    private ApplicationNumberGenerator() {
        // Utility class
    }

    public static String generate() {
        String datePart = LocalDate.now().format(DATE_FORMATTER);
        String randomPart = UUID.randomUUID().toString()
                .replace("-", "")
                .substring(0, 6)
                .toUpperCase();
        return "APP-" + datePart + "-" + randomPart;
    }
}
