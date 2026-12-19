package com.bank.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Exact decimal money utility for Ethiopian Birr (ETB).
 * Never uses float or double.
 */
public final class MoneyUtil {

    public static final String CURRENCY_CODE = "ETB";
    public static final int SCALE = 2;
    public static final BigDecimal ZERO = BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP);

    private MoneyUtil() {
    }

    /**
     * Parses a user-entered decimal string into a normalized BigDecimal(scale=2).
     */
    public static BigDecimal parse(String rawAmount) {
        if (rawAmount == null || rawAmount.trim().isEmpty()) {
            throw new BusinessException("Amount is required.");
        }
        String cleaned = rawAmount.trim().replace(",", "");
        try {
            BigDecimal parsed = new BigDecimal(cleaned);
            if (parsed.scale() > SCALE) {
                throw new BusinessException("Amount cannot have more than 2 decimal places.");
            }
            return normalize(parsed);
        } catch (NumberFormatException ex) {
            throw new BusinessException("Enter a valid numeric amount (e.g., 250.00).");
        }
    }

    /**
     * Parses a user-entered decimal string and validates that it is strictly greater than zero.
     */
    public static BigDecimal parsePositive(String rawAmount) {
        return requirePositive(parse(rawAmount));
    }

    /**
     * Normalizes a BigDecimal to scale 2 using HALF_UP rounding.
     */
    public static BigDecimal normalize(BigDecimal amount) {
        if (amount == null) {
            throw new BusinessException("Amount is required.");
        }
        return amount.setScale(SCALE, RoundingMode.HALF_UP);
    }

    /**
     * Validates that an amount is strictly greater than zero.
     */
    public static BigDecimal requirePositive(BigDecimal amount) {
        BigDecimal normalized = normalize(amount);
        if (normalized.compareTo(ZERO) <= 0) {
            throw new BusinessException("Amount must be greater than zero.");
        }
        return normalized;
    }

    /**
     * Validates that an initial balance is zero or positive.
     */
    public static BigDecimal requireNonNegative(BigDecimal amount) {
        BigDecimal normalized = normalize(amount);
        if (normalized.compareTo(ZERO) < 0) {
            throw new BusinessException("Amount cannot be negative.");
        }
        return normalized;
    }

    /**
     * Formats an amount in Ethiopian Birr, e.g., "ETB 1,250.00".
     */
    public static String formatEtb(BigDecimal amount) {
        BigDecimal value = amount == null ? ZERO : normalize(amount);
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
        DecimalFormat df = new DecimalFormat("#,##0.00", symbols);
        return CURRENCY_CODE + " " + df.format(value);
    }

    /**
     * Masks an account number for display in receipts/logs, keeping last 4 characters visible.
     */
    public static String maskAccountNumber(String accountNumber) {
        if (accountNumber == null || accountNumber.length() <= 4) {
            return accountNumber == null ? "-" : accountNumber;
        }
        int visible = 4;
        return "*".repeat(accountNumber.length() - visible) + accountNumber.substring(accountNumber.length() - visible);
    }
}
