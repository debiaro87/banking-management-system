package com.bank.dao;

import com.bank.model.Transaction;
import com.bank.model.TransactionStatus;
import com.bank.model.TransactionType;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** SQL for the transactions table. History is never edited or deleted. */
public class TransactionDao {

    private static final String SELECT =
            "SELECT id, transaction_reference, transaction_type, source_account_id, destination_account_id, "
                    + "amount, description, transaction_date, status FROM transactions ";
    private static final String NEWEST_FIRST = " ORDER BY transaction_date DESC, id DESC";

    public long insert(Connection connection, Transaction transaction) throws SQLException {
        return Jdbc.insert(connection,
                "INSERT INTO transactions (transaction_reference, transaction_type, source_account_id, "
                        + "destination_account_id, amount, description, status) VALUES (?, ?, ?, ?, ?, ?, ?)",
                transaction.reference(), transaction.type(), transaction.sourceAccountId(),
                transaction.destinationAccountId(), transaction.amount(),
                transaction.description(), transaction.status());
    }

    public Optional<Transaction> findByReference(Connection connection, String reference) throws SQLException {
        return Jdbc.one(connection, SELECT + "WHERE transaction_reference = ?", this::map, reference);
    }

    /** All transactions where the account sent or received money. */
    public List<Transaction> findByAccountId(Connection connection, long accountId) throws SQLException {
        return Jdbc.list(connection,
                SELECT + "WHERE source_account_id = ? OR destination_account_id = ?" + NEWEST_FIRST,
                this::map, accountId, accountId);
    }

    public List<Transaction> findRecent(Connection connection, int limit) throws SQLException {
        return Jdbc.list(connection, SELECT + NEWEST_FIRST + " LIMIT ?", this::map, limit);
    }

    public long count(Connection connection) throws SQLException {
        return Jdbc.count(connection, "SELECT COUNT(*) FROM transactions");
    }

    private Transaction map(ResultSet row) throws SQLException {
        return new Transaction(row.getLong("id"), row.getString("transaction_reference"),
                TransactionType.valueOf(row.getString("transaction_type")),
                row.getObject("source_account_id", Long.class),
                row.getObject("destination_account_id", Long.class),
                row.getBigDecimal("amount"), row.getString("description"),
                row.getTimestamp("transaction_date").toLocalDateTime(),
                TransactionStatus.valueOf(row.getString("status")));
    }
}
