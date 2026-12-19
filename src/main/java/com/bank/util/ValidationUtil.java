package com.bank.util;

import java.util.regex.Pattern;

/**
 * Input validation helper for user, customer, and password rules.
 */
public final class ValidationUtil {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9._-]{4,50}$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^(\\+?251|0)?[79]\\d{8}$|^\\+?[0-9\\- ]{7,20}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private ValidationUtil() {
    }

    public static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            throw new BusinessException(fieldName + " is required.");
        }
        return value.trim();
    }

    public static String validateUsername(String username) {
        String trimmed = requireNonBlank(username, "Username");
        if (!USERNAME_PATTERN.matcher(trimmed).matches()) {
            throw new BusinessException("Username must be 4-50 characters using letters, numbers, '.', '_' or '-'.");
        }
        return trimmed;
    }

    public static void validatePasswordStrength(String password) {
        validatePasswordStrength(password, 8, false);
    }

    public static void validatePasswordStrength(String password, int minLength, boolean requireSpecial) {
        int effectiveMin = Math.max(8, minLength);
        if (password == null || password.length() < effectiveMin) {
            throw new BusinessException("Password must be at least " + effectiveMin + " characters long.");
        }
        boolean hasLetter = password.chars().anyMatch(Character::isLetter);
        boolean hasDigit = password.chars().anyMatch(Character::isDigit);
        if (!hasLetter || !hasDigit) {
            throw new BusinessException("Password must contain at least one letter and one digit.");
        }
        if (requireSpecial) {
            boolean hasSpecial = password.chars().anyMatch(ch -> !Character.isLetterOrDigit(ch));
            if (!hasSpecial) {
                throw new BusinessException("Password must contain at least one special character (e.g., @, #, !, $).");
            }
        }
    }

    public static String validateFullName(String fullName) {
        String trimmed = requireNonBlank(fullName, "Full name");
        if (trimmed.length() < 2 || trimmed.length() > 120) {
            throw new BusinessException("Full name must be between 2 and 120 characters.");
        }
        return trimmed;
    }

    public static String validatePhone(String phone) {
        String trimmed = requireNonBlank(phone, "Phone number");
        if (!PHONE_PATTERN.matcher(trimmed).matches()) {
            throw new BusinessException("Enter a valid phone number (e.g., +251911223344 or 0911223344).");
        }
        return trimmed;
    }

    public static String validateOptionalEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            return null;
        }
        String trimmed = email.trim();
        if (trimmed.length() > 120 || !EMAIL_PATTERN.matcher(trimmed).matches()) {
            throw new BusinessException("Enter a valid email address.");
        }
        return trimmed;
    }

    public static String validateAddress(String address) {
        String trimmed = requireNonBlank(address, "Address");
        if (trimmed.length() > 255) {
            throw new BusinessException("Address must not exceed 255 characters.");
        }
        return trimmed;
    }
}
