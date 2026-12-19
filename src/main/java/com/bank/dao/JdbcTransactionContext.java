package com.bank.dao;

import java.sql.Connection;

/**
 * JDBC implementation of TransactionContext holding the shared Connection
 * whose auto-commit mode is disabled for the duration of the unit of work.
 */
public final class JdbcTransactionContext implements TransactionContext {

    private final Connection connection;

    public JdbcTransactionContext(Connection connection) {
        this.connection = connection;
    }

    public Connection getConnection() {
        return connection;
    }
}
