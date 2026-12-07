package com.bank.dao;

import com.bank.model.Role;
import com.bank.model.User;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

/**
 * SQL for the users table. Like every DAO here, it receives the Connection from the
 * caller, so that several operations can share one database transaction.
 */
public class UserDao {

    private static final String SELECT =
            "SELECT id, username, email, password_hash, role, created_at FROM users ";

    public long insert(Connection connection, User user) throws SQLException {
        return Jdbc.insert(connection,
                "INSERT INTO users (username, email, password_hash, role) VALUES (?, ?, ?, ?)",
                user.username(), user.email(), user.passwordHash(), user.role());
    }

    public Optional<User> findById(Connection connection, long id) throws SQLException {
        return Jdbc.one(connection, SELECT + "WHERE id = ?", this::map, id);
    }

    /** Used by login: the person may type a username or an email. */
    public Optional<User> findByUsernameOrEmail(Connection connection, String login) throws SQLException {
        return Jdbc.one(connection, SELECT + "WHERE username = ? OR email = ?", this::map, login, login);
    }

    public long countByRole(Connection connection, Role role) throws SQLException {
        return Jdbc.count(connection, "SELECT COUNT(*) FROM users WHERE role = ?", role);
    }

    public boolean updateEmail(Connection connection, long userId, String email) throws SQLException {
        return Jdbc.update(connection, "UPDATE users SET email = ? WHERE id = ?", email, userId) == 1;
    }

    public boolean updatePasswordHash(Connection connection, long userId, String hash) throws SQLException {
        return Jdbc.update(connection, "UPDATE users SET password_hash = ? WHERE id = ?", hash, userId) == 1;
    }

    private User map(ResultSet row) throws SQLException {
        return new User(row.getLong("id"), row.getString("username"), row.getString("email"),
                row.getString("password_hash"), Role.valueOf(row.getString("role")),
                row.getTimestamp("created_at").toLocalDateTime());
    }
}
