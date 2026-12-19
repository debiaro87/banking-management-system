package com.bank.dao;

import com.bank.config.DatabaseConnection;
import com.bank.model.AuthMethod;
import com.bank.model.LoginHistoryEntry;
import com.bank.model.LoginResult;
import com.bank.util.AppLogger;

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
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC implementation of LoginHistoryDao.
 */
public class JdbcLoginHistoryDao implements LoginHistoryDao {

    private static final Logger LOG = AppLogger.getLogger(JdbcLoginHistoryDao.class);
    private final ConnectionProvider connectionProvider;

    public JdbcLoginHistoryDao() {
        this(DatabaseConnection::getConnection);
    }

    public JdbcLoginHistoryDao(ConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    @Override
    public LoginHistoryEntry recordLogin(LoginHistoryEntry entry) {
        String sql = "INSERT INTO login_history (user_id, username, auth_method, login_result, failure_reason) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            JdbcHelper.setNullableLong(ps, 1, entry.getUserId());
            ps.setString(2, entry.getUsername());
            ps.setString(3, (entry.getAuthMethod() == null ? AuthMethod.PASSWORD : entry.getAuthMethod()).name());
            ps.setString(4, entry.getLoginResult().name());
            if (entry.getFailureReason() == null) {
                ps.setNull(5, Types.VARCHAR);
            } else {
                ps.setString(5, entry.getFailureReason());
            }
            ps.executeUpdate();
            entry.setId(JdbcHelper.extractGeneratedId(ps));
            return entry;
        } catch (SQLException ex) {
            if ("42S02".equals(ex.getSQLState())) {
                LOG.log(Level.WARNING, "login_history table not created yet; skipping login history insert.");
                return entry;
            }
            throw new DaoException("Failed to record login history.", ex);
        }
    }

    @Override
    public void recordLogout(long loginHistoryId, String logoutReason) {
        if (loginHistoryId <= 0) {
            return;
        }
        String sql = "UPDATE login_history SET logout_at = CURRENT_TIMESTAMP, logout_reason = ? WHERE id = ?";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, logoutReason);
            ps.setLong(2, loginHistoryId);
            ps.executeUpdate();
        } catch (SQLException ex) {
            if ("42S02".equals(ex.getSQLState())) {
                return;
            }
            throw new DaoException("Failed to update logout timestamp.", ex);
        }
    }

    @Override
    public List<LoginHistoryEntry> search(String keyword, LoginResult result, LocalDate startDate, LocalDate endDate) {
        StringBuilder sql = new StringBuilder(
                "SELECT id, user_id, username, auth_method, login_result, failure_reason, login_at, logout_at, logout_reason "
                        + "FROM login_history WHERE 1=1");
        List<Object> params = new ArrayList<>();

        if (keyword != null && !keyword.trim().isEmpty()) {
            sql.append(" AND (username LIKE ? OR failure_reason LIKE ?)");
            String pattern = "%" + keyword.trim() + "%";
            params.add(pattern);
            params.add(pattern);
        }
        if (result != null) {
            sql.append(" AND login_result = ?");
            params.add(result.name());
        }
        if (startDate != null) {
            sql.append(" AND login_at >= ?");
            params.add(Timestamp.valueOf(startDate.atStartOfDay()));
        }
        if (endDate != null) {
            sql.append(" AND login_at <= ?");
            params.add(Timestamp.valueOf(endDate.atTime(LocalTime.MAX)));
        }
        sql.append(" ORDER BY login_at DESC, id DESC LIMIT 500");

        List<LoginHistoryEntry> list = new ArrayList<>();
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
            if ("42S02".equals(ex.getSQLState())) {
                return list;
            }
            throw new DaoException("Failed to search login history.", ex);
        }
    }

    @Override
    public int countRecentConsecutiveFailures(String username, int maxRowsToInspect) {
        String sql = "SELECT login_result FROM login_history WHERE username = ? ORDER BY login_at DESC, id DESC LIMIT ?";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setInt(2, Math.max(1, maxRowsToInspect));
            int count = 0;
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    LoginResult res = LoginResult.valueOf(rs.getString("login_result"));
                    if (res == LoginResult.SUCCESS) {
                        break;
                    }
                    if (res == LoginResult.FAILED) {
                        count++;
                    }
                }
            }
            return count;
        } catch (SQLException ex) {
            if ("42S02".equals(ex.getSQLState())) {
                return 0;
            }
            throw new DaoException("Failed to check recent failed logins.", ex);
        }
    }

    private LoginHistoryEntry mapRow(ResultSet rs) throws SQLException {
        LoginHistoryEntry e = new LoginHistoryEntry();
        e.setId(rs.getLong("id"));
        e.setUserId(JdbcHelper.getNullableLong(rs, "user_id"));
        e.setUsername(rs.getString("username"));
        e.setAuthMethod(AuthMethod.valueOf(rs.getString("auth_method")));
        e.setLoginResult(LoginResult.valueOf(rs.getString("login_result")));
        e.setFailureReason(rs.getString("failure_reason"));
        e.setLoginAt(JdbcHelper.toLocalDateTime(rs.getTimestamp("login_at")));
        e.setLogoutAt(JdbcHelper.toLocalDateTime(rs.getTimestamp("logout_at")));
        e.setLogoutReason(rs.getString("logout_reason"));
        return e;
    }
}
