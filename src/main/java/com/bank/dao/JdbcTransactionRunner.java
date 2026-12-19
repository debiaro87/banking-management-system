package com.bank.dao;

import com.bank.config.DatabaseConnection;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Manages JDBC transaction boundaries (setAutoCommit(false), commit, rollback).
 */
public class JdbcTransactionRunner implements TransactionRunner {

    private final ConnectionProvider connectionProvider;

    public JdbcTransactionRunner() {
        this(DatabaseConnection::getConnection);
    }

    public JdbcTransactionRunner(ConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    @Override
    public <T> T runInTransaction(Callback<T> callback) {
        try (Connection conn = connectionProvider.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                T result = callback.execute(new JdbcTransactionContext(conn));
                conn.commit();
                return result;
            } catch (RuntimeException ex) {
                rollbackQuietly(conn, ex);
                throw ex;
            } catch (Exception ex) {
                rollbackQuietly(conn, ex);
                throw new DaoException("Database transaction failed and was rolled back.", ex);
            } finally {
                try {
                    conn.setAutoCommit(originalAutoCommit);
                } catch (SQLException ignored) {
                }
            }
        } catch (SQLException ex) {
            throw new DaoException("Could not open database transaction.", ex);
        }
    }

    private void rollbackQuietly(Connection conn, Exception primaryException) {
        try {
            conn.rollback();
        } catch (SQLException rollbackEx) {
            primaryException.addSuppressed(rollbackEx);
        }
    }
}
