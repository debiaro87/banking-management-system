package com.bank.dao;

import com.bank.config.DatabaseConnection;
import com.bank.model.AccountActivityReportRow;
import com.bank.model.AccountStatus;
import com.bank.model.AccountType;
import com.bank.model.BankTransaction;
import com.bank.model.TransactionReportSummary;
import com.bank.model.TransactionStatus;
import com.bank.model.TransactionType;
import com.bank.util.MoneyUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC implementation of TransactionDao.
 * Preserves immutable transaction history and computes consistent report totals.
 */
public class JdbcTransactionDao implements TransactionDao {

    private static final String BASE_SELECT =
            "SELECT t.id, t.reference_number, t.transaction_type, t.source_account_id, t.destination_account_id, "
                    + "t.amount, t.status, t.description, t.performed_by, t.reversal_of_transaction_id, t.created_at, "
                    + "sa.account_number AS source_account_number, "
                    + "sa.account_type AS source_account_type, "
                    + "sc.full_name AS source_owner_name, "
                    + "da.account_number AS destination_account_number, "
                    + "da.account_type AS destination_account_type, "
                    + "dc.full_name AS destination_owner_name, "
                    + "u.username AS performed_by_username "
                    + "FROM transactions t "
                    + "LEFT JOIN accounts sa ON t.source_account_id = sa.id "
                    + "LEFT JOIN customers sc ON sa.customer_id = sc.id "
                    + "LEFT JOIN accounts da ON t.destination_account_id = da.id "
                    + "LEFT JOIN customers dc ON da.customer_id = dc.id "
                    + "INNER JOIN users u ON t.performed_by = u.id ";

    private final ConnectionProvider connectionProvider;

    public JdbcTransactionDao() {
        this(DatabaseConnection::getConnection);
    }

    public JdbcTransactionDao(ConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    @Override
    public Optional<BankTransaction> findById(long id) {
        String sql = BASE_SELECT + "WHERE t.id = ?";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DaoException("Failed to fetch transaction by ID.", ex);
        }
    }

    @Override
    public Optional<BankTransaction> findByIdForUpdate(long id, TransactionContext context) {
        Connection conn = JdbcHelper.extractConnection(context);
        String sql = BASE_SELECT + "WHERE t.id = ? FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DaoException("Failed to lock transaction for update.", ex);
        }
    }

    @Override
    public Optional<BankTransaction> findByReferenceNumber(String referenceNumber) {
        String sql = BASE_SELECT + "WHERE t.reference_number = ?";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, referenceNumber);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DaoException("Failed to fetch transaction by reference number.", ex);
        }
    }

    @Override
    public boolean existsReversalFor(long originalTransactionId, TransactionContext context) {
        Connection conn = JdbcHelper.extractConnection(context);
        String sql = "SELECT 1 FROM transactions WHERE reversal_of_transaction_id = ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, originalTransactionId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException ex) {
            throw new DaoException("Failed to check existing reversal.", ex);
        }
    }

    @Override
    public BankTransaction create(BankTransaction tx, TransactionContext context) {
        Connection conn = JdbcHelper.extractConnection(context);
        String sql = "INSERT INTO transactions "
                + "(reference_number, transaction_type, source_account_id, destination_account_id, "
                + "amount, status, description, performed_by, reversal_of_transaction_id) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, tx.getReferenceNumber());
            ps.setString(2, tx.getTransactionType().name());
            JdbcHelper.setNullableLong(ps, 3, tx.getSourceAccountId());
            JdbcHelper.setNullableLong(ps, 4, tx.getDestinationAccountId());
            ps.setBigDecimal(5, MoneyUtil.normalize(tx.getAmount()));
            ps.setString(6, tx.getStatus().name());
            if (tx.getDescription() == null) {
                ps.setNull(7, Types.VARCHAR);
            } else {
                ps.setString(7, tx.getDescription());
            }
            ps.setLong(8, tx.getPerformedBy());
            JdbcHelper.setNullableLong(ps, 9, tx.getReversalOfTransactionId());
            ps.executeUpdate();
            tx.setId(JdbcHelper.extractGeneratedId(ps));
            return tx;
        } catch (SQLException ex) {
            throw new DaoException("Failed to persist transaction record.", ex);
        }
    }

    @Override
    public void updateStatus(long transactionId, TransactionStatus status, TransactionContext context) {
        Connection conn = JdbcHelper.extractConnection(context);
        String sql = "UPDATE transactions SET status = ? WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setLong(2, transactionId);
            ps.executeUpdate();
        } catch (SQLException ex) {
            throw new DaoException("Failed to update transaction status.", ex);
        }
    }

    @Override
    public List<BankTransaction> findByAccountId(long accountId) {
        String sql = BASE_SELECT
                + "WHERE t.source_account_id = ? OR t.destination_account_id = ? "
                + "ORDER BY t.created_at DESC, t.id DESC";
        List<BankTransaction> list = new ArrayList<>();
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, accountId);
            ps.setLong(2, accountId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException ex) {
            throw new DaoException("Failed to fetch account transactions.", ex);
        }
    }

    @Override
    public List<BankTransaction> search(String keyword,
                                        TransactionType type,
                                        TransactionStatus status,
                                        LocalDate startDate,
                                        LocalDate endDate,
                                        Long customerId) {
        StringBuilder sql = new StringBuilder(BASE_SELECT).append("WHERE 1=1");
        List<Object> params = new ArrayList<>();

        if (customerId != null) {
            sql.append(" AND (sa.customer_id = ? OR da.customer_id = ?)");
            params.add(customerId);
            params.add(customerId);
        }
        if (keyword != null && !keyword.trim().isEmpty()) {
            sql.append(" AND (t.reference_number LIKE ? OR sa.account_number LIKE ? OR da.account_number LIKE ?)");
            String pattern = "%" + keyword.trim() + "%";
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }
        if (type != null) {
            sql.append(" AND t.transaction_type = ?");
            params.add(type.name());
        }
        if (status != null) {
            sql.append(" AND t.status = ?");
            params.add(status.name());
        }
        if (startDate != null) {
            sql.append(" AND t.created_at >= ?");
            params.add(Timestamp.valueOf(startDate.atStartOfDay()));
        }
        if (endDate != null) {
            sql.append(" AND t.created_at <= ?");
            params.add(Timestamp.valueOf(endDate.atTime(LocalTime.MAX)));
        }

        sql.append(" ORDER BY t.created_at DESC, t.id DESC LIMIT 500");

        List<BankTransaction> list = new ArrayList<>();
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException ex) {
            throw new DaoException("Failed to search transactions.", ex);
        }
    }

    @Override
    public TransactionReportSummary generateSummary(LocalDate startDate, LocalDate endDate) {
        // Excludes compensating reversal rows (reversal_of_transaction_id IS NOT NULL) from deposit/withdrawal/transfer
        // active totals, and reports reversed original transactions separately to avoid double-counting.
        String sql = "SELECT "
                + "COUNT(*) AS total_count, "
                + "SUM(CASE WHEN status = 'SUCCESSFUL' AND reversal_of_transaction_id IS NULL THEN 1 ELSE 0 END) AS successful_count, "
                + "SUM(CASE WHEN status = 'REVERSED' THEN 1 ELSE 0 END) AS reversed_count, "
                + "SUM(CASE WHEN status = 'FAILED' THEN 1 ELSE 0 END) AS failed_count, "
                + "COALESCE(SUM(CASE WHEN transaction_type = 'DEPOSIT' AND status = 'SUCCESSFUL' AND reversal_of_transaction_id IS NULL THEN amount ELSE 0 END), 0.00) AS deposit_total, "
                + "COALESCE(SUM(CASE WHEN transaction_type = 'WITHDRAWAL' AND status = 'SUCCESSFUL' AND reversal_of_transaction_id IS NULL THEN amount ELSE 0 END), 0.00) AS withdrawal_total, "
                + "COALESCE(SUM(CASE WHEN transaction_type = 'TRANSFER' AND status = 'SUCCESSFUL' AND reversal_of_transaction_id IS NULL THEN amount ELSE 0 END), 0.00) AS transfer_total, "
                + "COALESCE(SUM(CASE WHEN status = 'REVERSED' THEN amount ELSE 0 END), 0.00) AS reversed_total, "
                + "COALESCE(SUM(CASE WHEN status = 'FAILED' THEN amount ELSE 0 END), 0.00) AS failed_total "
                + "FROM transactions WHERE created_at >= ? AND created_at <= ?";

        TransactionReportSummary summary = new TransactionReportSummary();
        summary.setStartDate(startDate);
        summary.setEndDate(endDate);

        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.valueOf(startDate.atStartOfDay()));
            ps.setTimestamp(2, Timestamp.valueOf(endDate.atTime(LocalTime.MAX)));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    summary.setTotalTransactions(rs.getLong("total_count"));
                    summary.setSuccessfulCount(rs.getLong("successful_count"));
                    summary.setReversedCount(rs.getLong("reversed_count"));
                    summary.setFailedCount(rs.getLong("failed_count"));

                    BigDecimal deposits = MoneyUtil.normalize(rs.getBigDecimal("deposit_total"));
                    BigDecimal withdrawals = MoneyUtil.normalize(rs.getBigDecimal("withdrawal_total"));
                    BigDecimal transfers = MoneyUtil.normalize(rs.getBigDecimal("transfer_total"));
                    BigDecimal reversed = MoneyUtil.normalize(rs.getBigDecimal("reversed_total"));
                    BigDecimal failed = MoneyUtil.normalize(rs.getBigDecimal("failed_total"));

                    summary.setDepositTotal(deposits);
                    summary.setWithdrawalTotal(withdrawals);
                    summary.setTransferTotal(transfers);
                    summary.setSuccessfulTotal(MoneyUtil.normalize(deposits.add(withdrawals).add(transfers)));
                    summary.setReversedTotal(reversed);
                    summary.setFailedTotal(failed);
                    summary.setNetCashFlow(MoneyUtil.normalize(deposits.subtract(withdrawals)));
                }
            }
            return summary;
        } catch (SQLException ex) {
            throw new DaoException("Failed to generate transaction report summary.", ex);
        }
    }

    @Override
    public List<AccountActivityReportRow> generateAccountActivityReport(LocalDate startDate, LocalDate endDate) {
        String sql = "SELECT a.account_number, c.customer_number, c.full_name, a.account_type, a.status, a.balance, "
                + "COUNT(t.id) AS tx_count, COALESCE(SUM(t.amount), 0.00) AS period_volume "
                + "FROM accounts a "
                + "INNER JOIN customers c ON a.customer_id = c.id "
                + "LEFT JOIN transactions t ON (t.source_account_id = a.id OR t.destination_account_id = a.id) "
                + "AND t.status = 'SUCCESSFUL' AND t.reversal_of_transaction_id IS NULL "
                + "AND t.created_at >= ? AND t.created_at <= ? "
                + "GROUP BY a.id, a.account_number, c.customer_number, c.full_name, a.account_type, a.status, a.balance "
                + "ORDER BY a.account_number ASC";

        List<AccountActivityReportRow> rows = new ArrayList<>();
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.valueOf(startDate.atStartOfDay()));
            ps.setTimestamp(2, Timestamp.valueOf(endDate.atTime(LocalTime.MAX)));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    AccountActivityReportRow row = new AccountActivityReportRow();
                    row.setAccountNumber(rs.getString("account_number"));
                    row.setCustomerNumber(rs.getString("customer_number"));
                    row.setCustomerName(rs.getString("full_name"));
                    row.setAccountType(AccountType.valueOf(rs.getString("account_type")));
                    row.setStatus(AccountStatus.valueOf(rs.getString("status")));
                    row.setCurrentBalance(MoneyUtil.normalize(rs.getBigDecimal("balance")));
                    row.setTransactionCount(rs.getLong("tx_count"));
                    row.setPeriodVolume(MoneyUtil.normalize(rs.getBigDecimal("period_volume")));
                    rows.add(row);
                }
            }
            return rows;
        } catch (SQLException ex) {
            throw new DaoException("Failed to generate account activity report.", ex);
        }
    }

    private BankTransaction mapRow(ResultSet rs) throws SQLException {
        BankTransaction tx = new BankTransaction();
        tx.setId(rs.getLong("id"));
        tx.setReferenceNumber(rs.getString("reference_number"));
        tx.setTransactionType(TransactionType.valueOf(rs.getString("transaction_type")));
        tx.setSourceAccountId(JdbcHelper.getNullableLong(rs, "source_account_id"));
        tx.setDestinationAccountId(JdbcHelper.getNullableLong(rs, "destination_account_id"));
        tx.setAmount(MoneyUtil.normalize(rs.getBigDecimal("amount")));
        tx.setStatus(TransactionStatus.valueOf(rs.getString("status")));
        tx.setDescription(rs.getString("description"));
        tx.setPerformedBy(rs.getLong("performed_by"));
        tx.setReversalOfTransactionId(JdbcHelper.getNullableLong(rs, "reversal_of_transaction_id"));
        tx.setCreatedAt(JdbcHelper.toLocalDateTime(rs.getTimestamp("created_at")));
        tx.setSourceAccountNumber(rs.getString("source_account_number"));
        String srcType = rs.getString("source_account_type");
        tx.setSourceAccountType(srcType == null ? null : AccountType.valueOf(srcType));
        tx.setSourceAccountOwnerName(rs.getString("source_owner_name"));
        tx.setDestinationAccountNumber(rs.getString("destination_account_number"));
        String destType = rs.getString("destination_account_type");
        tx.setDestinationAccountType(destType == null ? null : AccountType.valueOf(destType));
        tx.setDestinationAccountOwnerName(rs.getString("destination_owner_name"));
        tx.setPerformedByUsername(rs.getString("performed_by_username"));
        return tx;
    }
}
