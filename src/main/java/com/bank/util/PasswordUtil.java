package com.bank.util;

import org.mindrot.jbcrypt.BCrypt;

/**
 * BCrypt password hashing and verification utility.
 * Never logs or stores plaintext passwords.
 */
public final class PasswordUtil {

    private static final int WORK_FACTOR = 10;

    private PasswordUtil() {
    }

    /**
     * Hashes a plaintext password using BCrypt with a generated salt.
     */
    public static String hashPassword(String plainPassword) {
        if (plainPassword == null || plainPassword.isEmpty()) {
            throw new IllegalArgumentException("Password must not be empty.");
        }
        return BCrypt.hashpw(plainPassword, BCrypt.gensalt(WORK_FACTOR));
    }

    /**
     * Verifies a plaintext password against a stored BCrypt hash.
     */
    public static boolean verifyPassword(String plainPassword, String storedHash) {
        if (plainPassword == null || plainPassword.isEmpty() || storedHash == null || storedHash.isEmpty()) {
            return false;
        }
        try {
            return BCrypt.checkpw(plainPassword, storedHash);
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}
