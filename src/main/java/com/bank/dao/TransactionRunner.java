package com.bank.dao;

/**
 * Executes multi-step operations atomically (all changes commit together or roll back together).
 */
@FunctionalInterface
public interface TransactionRunner {

    @FunctionalInterface
    interface Callback<T> {
        T execute(TransactionContext context);
    }

    <T> T runInTransaction(Callback<T> callback);
}
