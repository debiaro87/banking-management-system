package com.bank.dao;

/**
 * Unchecked exception for database persistence failures.
 * Wraps technical SQLExceptions without exposing credentials or raw SQL to the UI.
 */
public class DaoException extends RuntimeException {

    public DaoException(String message) {
        super(message);
    }

    public DaoException(String message, Throwable cause) {
        super(message, cause);
    }
}
