package com.bank.dao;

import com.bank.model.Account;
import com.bank.model.AccountStatus;
import com.bank.model.AccountType;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** SQL for the accounts table. */
public class AccountDao {

    private static final String SELECT =
            "SELECT id, customer_id, account_number, balance, account_type, status, created_at FROM accounts ";

    public long insert(Connection connection, Account account) throws SQLException {
        return Jdbc.insert(connection,
                "INSERT INTO accounts (customer_id, account_number, balance, account_type, status) "
                        + "VALUES (?, ?, ?, ?, ?)",
                account.customerId(), account.accountNumber(), account.balance(),
                account.type(), account.status());
    }

    public Optional<Account> findById(Connection connection, long id) throws SQLException {
        return Jdbc.one(connection, SELECT + "WHERE id = ?", this::map, id);
    }

    public Optional<Account> findByCustomerId(Connection connection, long customerId) throws SQLException {
        return Jdbc.one(connection, SELECT + "WHERE customer_id = ?", this::map, customerId);
    }

    public Optional<Account> findByNumber(Connection connection, String accountNumber) throws SQLException {
        return Jdbc.one(connection, SELECT + "WHERE account_number = ?", this::map, accountNumber);
    }

    public List<Account> findAll(Connection connection) throws SQLException {
        return Jdbc.list(connection, SELECT + "ORDER BY account_number", this::map);
    }

    public boolean updateStatus(Connection connection, long accountId, AccountStatus status) throws SQLException {
        return Jdbc.update(connection, "UPDATE accounts SET status = ? WHERE id = ?", status, accountId) == 1;
    }

    public boolean updateBalance(Connection connection, long accountId, BigDecimal newBalance) throws SQLException {
        return Jdbc.update(connection, "UPDATE accounts SET balance = ? WHERE id = ?", newBalance, accountId) == 1;
    }

    public long count(Connection connection) throws SQLException {
        return Jdbc.count(connection, "SELECT COUNT(*) FROM accounts");
    }

    public long countByStatus(Connection connection, AccountStatus status) throws SQLException {
        return Jdbc.count(connection, "SELECT COUNT(*) FROM accounts WHERE status = ?", status);
    }

    private Account map(ResultSet row) throws SQLException {
        return new Account(row.getLong("id"), row.getLong("customer_id"), row.getString("account_number"),
                row.getBigDecimal("balance"), AccountType.valueOf(row.getString("account_type")),
                AccountStatus.valueOf(row.getString("status")),
                row.getTimestamp("created_at").toLocalDateTime());
    }
}
