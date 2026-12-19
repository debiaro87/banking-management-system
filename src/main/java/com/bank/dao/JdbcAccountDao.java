package com.bank.dao;

import com.bank.config.DatabaseConnection;
import com.bank.model.Account;
import com.bank.model.AccountStatus;
import com.bank.model.AccountType;
import com.bank.util.MoneyUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC implementation of AccountDao.
 * Uses SELECT ... FOR UPDATE inside active transactions to prevent concurrent balance race conditions.
 */
public class JdbcAccountDao implements AccountDao {

    private static final String BASE_SELECT =
            "SELECT a.id, a.customer_id, a.account_number, a.account_type, a.balance, a.status, "
                    + "a.created_at, a.updated_at, c.customer_number, c.full_name AS customer_name "
                    + "FROM accounts a "
                    + "INNER JOIN customers c ON a.customer_id = c.id ";

    private final ConnectionProvider connectionProvider;

    public JdbcAccountDao() {
        this(DatabaseConnection::getConnection);
    }

    public JdbcAccountDao(ConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    @Override
    public Optional<Account> findById(long id) {
        String sql = BASE_SELECT + "WHERE a.id = ?";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DaoException("Failed to fetch account by ID.", ex);
        }
    }

    @Override
    public Optional<Account> findByIdForUpdate(long id, TransactionContext context) {
        Connection conn = JdbcHelper.extractConnection(context);
        String sql = BASE_SELECT + "WHERE a.id = ? FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DaoException("Failed to lock account row for update.", ex);
        }
    }

    @Override
    public Optional<Account> findByAccountNumber(String accountNumber) {
        String sql = BASE_SELECT + "WHERE a.account_number = ?";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, accountNumber);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DaoException("Failed to fetch account by number.", ex);
        }
    }

    @Override
    public List<Account> findByCustomerId(long customerId) {
        String sql = BASE_SELECT + "WHERE a.customer_id = ? ORDER BY a.id ASC";
        List<Account> list = new ArrayList<>();
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException ex) {
            throw new DaoException("Failed to fetch customer accounts.", ex);
        }
    }

    @Override
    public List<Account> findAll() {
        return search(null, null);
    }

    @Override
    public List<Account> search(String keyword, AccountStatus status) {
        StringBuilder sql = new StringBuilder(BASE_SELECT).append("WHERE 1=1");
        List<Object> params = new ArrayList<>();

        if (keyword != null && !keyword.trim().isEmpty()) {
            sql.append(" AND (a.account_number LIKE ? OR c.customer_number LIKE ? OR c.full_name LIKE ?)");
            String pattern = "%" + keyword.trim() + "%";
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }
        if (status != null) {
            sql.append(" AND a.status = ?");
            params.add(status.name());
        }
        sql.append(" ORDER BY a.id ASC");

        List<Account> list = new ArrayList<>();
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
            throw new DaoException("Failed to search accounts.", ex);
        }
    }

    @Override
    public Account create(Account account) {
        try (Connection conn = connectionProvider.getConnection()) {
            return createWithConnection(account, conn);
        } catch (SQLException ex) {
            throw new DaoException("Failed to open bank account.", ex);
        }
    }

    @Override
    public Account create(Account account, TransactionContext context) {
        try {
            return createWithConnection(account, JdbcHelper.extractConnection(context));
        } catch (SQLException ex) {
            throw new DaoException("Failed to open bank account within transaction.", ex);
        }
    }

    private Account createWithConnection(Account account, Connection conn) throws SQLException {
        String sql = "INSERT INTO accounts (customer_id, account_number, account_type, balance, status) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, account.getCustomerId());
            ps.setString(2, account.getAccountNumber());
            ps.setString(3, account.getAccountType().name());
            ps.setBigDecimal(4, MoneyUtil.normalize(account.getBalance()));
            ps.setString(5, account.getStatus().name());
            ps.executeUpdate();
            account.setId(JdbcHelper.extractGeneratedId(ps));
            return account;
        }
    }

    @Override
    public void updateBalance(long accountId, BigDecimal newBalance, TransactionContext context) {
        Connection conn = JdbcHelper.extractConnection(context);
        String sql = "UPDATE accounts SET balance = ? WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, MoneyUtil.normalize(newBalance));
            ps.setLong(2, accountId);
            int updated = ps.executeUpdate();
            if (updated != 1) {
                throw new DaoException("Account balance update affected " + updated + " rows.");
            }
        } catch (SQLException ex) {
            throw new DaoException("Failed to update account balance.", ex);
        }
    }

    @Override
    public void updateStatus(long accountId, AccountStatus status) {
        String sql = "UPDATE accounts SET status = ? WHERE id = ?";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setLong(2, accountId);
            ps.executeUpdate();
        } catch (SQLException ex) {
            throw new DaoException("Failed to update account status.", ex);
        }
    }

    @Override
    public long countAll() {
        String sql = "SELECT COUNT(*) FROM accounts";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getLong(1) : 0L;
        } catch (SQLException ex) {
            throw new DaoException("Failed to count accounts.", ex);
        }
    }

    @Override
    public long countByStatus(AccountStatus status) {
        String sql = "SELECT COUNT(*) FROM accounts WHERE status = ?";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        } catch (SQLException ex) {
            throw new DaoException("Failed to count accounts by status.", ex);
        }
    }

    @Override
    public BigDecimal sumAllBalances() {
        String sql = "SELECT COALESCE(SUM(balance), 0.00) FROM accounts WHERE status <> 'CLOSED'";
        return sumBalanceQuery(sql);
    }

    @Override
    public BigDecimal sumActiveBalances() {
        String sql = "SELECT COALESCE(SUM(balance), 0.00) FROM accounts WHERE status = 'ACTIVE'";
        return sumBalanceQuery(sql);
    }

    private BigDecimal sumBalanceQuery(String sql) {
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                BigDecimal total = rs.getBigDecimal(1);
                return total == null ? MoneyUtil.ZERO : MoneyUtil.normalize(total);
            }
            return MoneyUtil.ZERO;
        } catch (SQLException ex) {
            throw new DaoException("Failed to compute total balances.", ex);
        }
    }

    private Account mapRow(ResultSet rs) throws SQLException {
        Account account = new Account();
        account.setId(rs.getLong("id"));
        account.setCustomerId(rs.getLong("customer_id"));
        account.setAccountNumber(rs.getString("account_number"));
        account.setAccountType(AccountType.valueOf(rs.getString("account_type")));
        account.setBalance(MoneyUtil.normalize(rs.getBigDecimal("balance")));
        account.setStatus(AccountStatus.valueOf(rs.getString("status")));
        account.setCreatedAt(JdbcHelper.toLocalDateTime(rs.getTimestamp("created_at")));
        account.setUpdatedAt(JdbcHelper.toLocalDateTime(rs.getTimestamp("updated_at")));
        account.setCustomerNumber(rs.getString("customer_number"));
        account.setCustomerName(rs.getString("customer_name"));
        return account;
    }
}
