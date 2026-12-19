package com.loanorigination.utility;

import java.time.LocalDate;
import java.time.Period;
import java.util.regex.Pattern;

/**
 * Common validation helper methods used across services and console input.
 */
public final class InputValidator {

    private static final Pattern TEN_DIGIT_MOBILE_PATTERN = Pattern.compile("^\\d{10}$");

    private InputValidator() {
        // Utility class
    }

    public static boolean isValidMobileNumber(String mobileNumber) {
        return mobileNumber != null && TEN_DIGIT_MOBILE_PATTERN.matcher(mobileNumber.trim()).matches();
    }

    public static boolean isNotBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }

    public static boolean isDateOfBirthValid(LocalDate dateOfBirth, LocalDate referenceDate) {
        return dateOfBirth != null && referenceDate != null && !dateOfBirth.isAfter(referenceDate);
    }

    /**
     * Calculates completed years of age on the given reference date.
     */
    public static int calculateCompletedYears(LocalDate dateOfBirth, LocalDate referenceDate) {
        if (dateOfBirth == null || referenceDate == null) {
            throw new IllegalArgumentException("Date of birth and reference date cannot be null.");
        }
        return Period.between(dateOfBirth, referenceDate).getYears();
    }
}
