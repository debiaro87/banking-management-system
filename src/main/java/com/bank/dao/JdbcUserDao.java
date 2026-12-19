package com.bank.dao;

import com.bank.config.DatabaseConnection;
import com.bank.model.Role;
import com.bank.model.User;
import com.bank.model.UserStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC implementation of UserDao using PreparedStatement for all queries.
 */
public class JdbcUserDao implements UserDao {

    private final ConnectionProvider connectionProvider;

    public JdbcUserDao() {
        this(DatabaseConnection::getConnection);
    }

    public JdbcUserDao(ConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    @Override
    public Optional<User> findById(long id) {
        String sql = "SELECT id, username, password_hash, role, status, created_at, updated_at FROM users WHERE id = ?";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DaoException("Failed to look up user by ID.", ex);
        }
    }

    @Override
    public Optional<User> findByUsername(String username) {
        String sql = "SELECT id, username, password_hash, role, status, created_at, updated_at FROM users WHERE username = ?";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DaoException("Failed to look up user by username.", ex);
        }
    }

    @Override
    public List<User> findAll() {
        return search(null, null, null);
    }

    @Override
    public List<User> search(String keyword, Role role, UserStatus status) {
        StringBuilder sql = new StringBuilder(
                "SELECT id, username, password_hash, role, status, created_at, updated_at FROM users WHERE 1=1");
        List<Object> params = new ArrayList<>();

        if (keyword != null && !keyword.trim().isEmpty()) {
            sql.append(" AND username LIKE ?");
            params.add("%" + keyword.trim() + "%");
        }
        if (role != null) {
            sql.append(" AND role = ?");
            params.add(role.name());
        }
        if (status != null) {
            sql.append(" AND status = ?");
            params.add(status.name());
        }
        sql.append(" ORDER BY id ASC");

        List<User> results = new ArrayList<>();
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    results.add(mapRow(rs));
                }
            }
            return results;
        } catch (SQLException ex) {
            throw new DaoException("Failed to search users.", ex);
        }
    }

    @Override
    public User create(User user) {
        try (Connection conn = connectionProvider.getConnection()) {
            return createWithConnection(user, conn);
        } catch (SQLException ex) {
            throw new DaoException("Failed to create user record.", ex);
        }
    }

    @Override
    public User create(User user, TransactionContext context) {
        try {
            return createWithConnection(user, JdbcHelper.extractConnection(context));
        } catch (SQLException ex) {
            throw new DaoException("Failed to create user record within transaction.", ex);
        }
    }

    private User createWithConnection(User user, Connection conn) throws SQLException {
        String sql = "INSERT INTO users (username, password_hash, role, status) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, user.getUsername());
            ps.setString(2, user.getPasswordHash());
            ps.setString(3, user.getRole().name());
            ps.setString(4, user.getStatus().name());
            ps.executeUpdate();
            user.setId(JdbcHelper.extractGeneratedId(ps));
            return user;
        }
    }

    @Override
    public void updateRoleAndStatus(long userId, Role role, UserStatus status) {
        String sql = "UPDATE users SET role = ?, status = ? WHERE id = ?";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, role.name());
            ps.setString(2, status.name());
            ps.setLong(3, userId);
            ps.executeUpdate();
        } catch (SQLException ex) {
            throw new DaoException("Failed to update user role/status.", ex);
        }
    }

    @Override
    public void updatePasswordHash(long userId, String passwordHash) {
        String sql = "UPDATE users SET password_hash = ? WHERE id = ?";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, passwordHash);
            ps.setLong(2, userId);
            ps.executeUpdate();
        } catch (SQLException ex) {
            throw new DaoException("Failed to update user password.", ex);
        }
    }

    @Override
    public long countAll() {
        String sql = "SELECT COUNT(*) FROM users";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getLong(1) : 0L;
        } catch (SQLException ex) {
            throw new DaoException("Failed to count users.", ex);
        }
    }

    @Override
    public long countByRole(Role role) {
        String sql = "SELECT COUNT(*) FROM users WHERE role = ?";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, role.name());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        } catch (SQLException ex) {
            throw new DaoException("Failed to count users by role.", ex);
        }
    }

    private User mapRow(ResultSet rs) throws SQLException {
        User user = new User();
        user.setId(rs.getLong("id"));
        user.setUsername(rs.getString("username"));
        user.setPasswordHash(rs.getString("password_hash"));
        user.setRole(Role.valueOf(rs.getString("role")));
        user.setStatus(UserStatus.valueOf(rs.getString("status")));
        user.setCreatedAt(JdbcHelper.toLocalDateTime(rs.getTimestamp("created_at")));
        user.setUpdatedAt(JdbcHelper.toLocalDateTime(rs.getTimestamp("updated_at")));
        return user;
    }
}
