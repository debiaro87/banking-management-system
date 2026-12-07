package com.bank;

import com.bank.dao.AccountDao;
import com.bank.dao.CustomerDao;
import com.bank.dao.TransactionDao;
import com.bank.dao.UserDao;
import com.bank.model.*;
import com.bank.util.DatabaseConnection;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * Run this to check the tables and DAO classes against your real database.
 * Everything happens in one database transaction that is rolled back at the end,
 * so no test data remains.
 */
public class DatabaseCheck {

    private static int passed;
    private static int failed;

    private interface SqlAction {
        void run() throws SQLException;
    }

    public static void main(String[] args) {
        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                runChecks(connection);
            } finally {
                connection.rollback();
                System.out.println("Test data rolled back.");
            }
        } catch (Exception e) {
            failed++;
            System.out.println("FAIL  Check stopped: " + e.getMessage());
        }
        System.out.println("Result: " + passed + " passed, " + failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }

    private static void runChecks(Connection c) throws SQLException {
        UserDao users = new UserDao();
        CustomerDao customers = new CustomerDao();
        AccountDao accounts = new AccountDao();
        TransactionDao transactions = new TransactionDao();

        // A unique tag so the test rows cannot clash with real ones.
        String tag = Long.toString(System.currentTimeMillis());

        long userId = users.insert(c, new User(0, "check" + tag, tag + "@check.local",
                "not-a-real-hash", Role.CUSTOMER, null));
        check("Save and read a user",
                users.findByUsernameOrEmail(c, tag + "@check.local").map(User::id).orElse(0L) == userId);

        long customerId = customers.insert(c, new Customer(0, userId, "Check Person " + tag,
                tag, "Test address", null));
        check("Save and read a customer", customers.findByUserId(c, userId).isPresent());
        check("Search customers by name", customers.search(c, "Person " + tag).size() == 1);
        check("Search treats % as ordinary text", customers.search(c, "%" + tag).isEmpty());

        customers.update(c, new Customer(customerId, userId, "Renamed " + tag, tag, "New address", null));
        check("Update a customer",
                customers.findById(c, customerId).orElseThrow().address().equals("New address"));

        String number = "T" + tag;
        long accountId = accounts.insert(c, new Account(0, customerId, number,
                new BigDecimal("1000.50"), AccountType.SAVINGS, AccountStatus.ACTIVE, null));
        check("Save and read an account with an exact balance",
                accounts.findByNumber(c, number).orElseThrow().balance().compareTo(new BigDecimal("1000.50")) == 0);

        accounts.updateStatus(c, accountId, AccountStatus.INACTIVE);
        check("Deactivate an account",
                accounts.findById(c, accountId).orElseThrow().status() == AccountStatus.INACTIVE);

        String reference = "CHK-" + tag;
        transactions.insert(c, new Transaction(0, reference, TransactionType.DEPOSIT, null, accountId,
                new BigDecimal("250.00"), "Check deposit", null, TransactionStatus.SUCCESS));
        Transaction saved = transactions.findByReference(c, reference).orElseThrow();
        check("Save and read a deposit (no source account)",
                saved.sourceAccountId() == null && saved.destinationAccountId() == accountId);
        check("List the account's history", transactions.findByAccountId(c, accountId).size() == 1);

        rejected("Duplicate username is rejected", () -> users.insert(c,
                new User(0, "check" + tag, "other" + tag + "@check.local", "x", Role.CUSTOMER, null)));
        rejected("Negative balance is rejected", () ->
                accounts.updateBalance(c, accountId, new BigDecimal("-1.00")));
        rejected("Second account for one customer is rejected", () -> accounts.insert(c,
                new Account(0, customerId, "U" + tag, BigDecimal.ZERO,
                        AccountType.SAVINGS, AccountStatus.ACTIVE, null)));
        rejected("Zero amount is rejected", () -> transactions.insert(c,
                new Transaction(0, "Z-" + tag, TransactionType.DEPOSIT, null, accountId,
                        BigDecimal.ZERO, null, null, TransactionStatus.SUCCESS)));
        rejected("Transfer to the same account is rejected", () -> transactions.insert(c,
                new Transaction(0, "S-" + tag, TransactionType.TRANSFER, accountId, accountId,
                        BigDecimal.ONE, null, null, TransactionStatus.SUCCESS)));
    }

    private static void check(String name, boolean ok) {
        if (ok) {
            passed++;
        } else {
            failed++;
        }
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
    }

    /** Passes only if the database refuses the action because of a constraint. */
    private static void rejected(String name, SqlAction action) {
        try {
            action.run();
            check(name, false);
        } catch (SQLException e) {
            // 1062 = duplicate value, 3819 = CHECK constraint violated
            boolean constraint = e.getErrorCode() == 1062 || e.getErrorCode() == 3819;
            if (!constraint) {
                System.out.println("      Unexpected error: " + e.getMessage());
            }
            check(name, constraint);
        }
    }
}
