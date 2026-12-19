package com.bank.util;

/**
 * Thrown when the current user lacks permission to perform a requested service operation.
 */
public class AuthorizationException extends RuntimeException {

    public AuthorizationException(String message) {
        super(message);
    }
}
