package com.bank.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Abstraction for biometric verification (enables swapping simulation for real SDK later).
 */
public interface BiometricVerifier {

    String generateEnrollmentToken();

    boolean verify(String presentedToken, String storedHash);

    /**
     * Software simulation implementation using BCrypt-hashed random tokens.
     */
    class SimulatedBiometricVerifier implements BiometricVerifier {

        private static final SecureRandom RANDOM = new SecureRandom();

        @Override
        public String generateEnrollmentToken() {
            byte[] bytes = new byte[24];
            RANDOM.nextBytes(bytes);
            return "SIM-BIO-" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        }

        @Override
        public boolean verify(String presentedToken, String storedHash) {
            if (presentedToken == null || presentedToken.isBlank() || storedHash == null || storedHash.isBlank()) {
                return false;
            }
            return com.bank.util.PasswordUtil.verifyPassword(presentedToken, storedHash);
        }

        public static String sha256Hex(String input) {
            try {
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
                StringBuilder hex = new StringBuilder();
                for (byte b : digest) {
                    hex.append(String.format("%02x", b));
                }
                return hex.toString();
            } catch (NoSuchAlgorithmException e) {
                throw new IllegalStateException("SHA-256 unavailable", e);
            }
        }
    }
}
