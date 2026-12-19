package com.bank.util;

import com.bank.model.AccountType;
import com.bank.model.TransactionType;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Generates unique identifiers for customers, accounts, and transactions.
 */
public final class ReferenceGenerator {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private ReferenceGenerator() {
    }

    public static String generateCustomerNumber() {
        int suffix = 100_000 + RANDOM.nextInt(900_000);
        return "CUST-" + suffix;
    }

    public static String generateAccountNumber(AccountType type) {
        String prefix = type == AccountType.SAVINGS ? "1001" : "2001";
        long randomPart = 10_000_000L + (Math.abs(RANDOM.nextLong()) % 90_000_000L);
        return prefix + randomPart;
    }

    public static String generateTransactionReference(TransactionType type) {
        String prefix = switch (type) {
            case DEPOSIT -> "DEP";
            case WITHDRAWAL -> "WDR";
            case TRANSFER -> "TRF";
        };
        int randomPart = 1000 + RANDOM.nextInt(9000);
        return prefix + "-" + LocalDateTime.now().format(DATE_FORMAT) + "-" + randomPart;
    }
}
