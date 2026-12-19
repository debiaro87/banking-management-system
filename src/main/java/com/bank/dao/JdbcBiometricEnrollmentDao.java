package com.bank.dao;

import com.bank.config.DatabaseConnection;
import com.bank.model.BiometricEnrollment;
import com.bank.model.BiometricStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;

/**
 * JDBC persistence for BMS SecureID simulated biometric enrollments.
 */
public class JdbcBiometricEnrollmentDao implements BiometricEnrollmentDao {

    private final ConnectionProvider connectionProvider;

    public JdbcBiometricEnrollmentDao() {
        this(DatabaseConnection::getConnection);
    }

    public JdbcBiometricEnrollmentDao(ConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    @Override
    public Optional<BiometricEnrollment> findByUserId(long userId) {
        String sql = "SELECT id, user_id, template_token_hash, enrolled_label, status, enrolled_at, updated_at "
                + "FROM biometric_enrollments WHERE user_id = ?";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            if ("42S02".equals(ex.getSQLState())) {
                return Optional.empty();
            }
            throw new DaoException("Failed to look up SecureID enrollment.", ex);
        }
    }

    @Override
    public BiometricEnrollment upsert(BiometricEnrollment enrollment) {
        String sql = "INSERT INTO biometric_enrollments (user_id, template_token_hash, enrolled_label, status) "
                + "VALUES (?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE template_token_hash = VALUES(template_token_hash), "
                + "enrolled_label = VALUES(enrolled_label), status = VALUES(status)";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, enrollment.getUserId());
            ps.setString(2, enrollment.getTemplateTokenHash());
            ps.setString(3, enrollment.getEnrolledLabel());
            ps.setString(4, enrollment.getStatus().name());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    enrollment.setId(keys.getLong(1));
                }
            }
            return enrollment;
        } catch (SQLException ex) {
            throw new DaoException("Failed to save SecureID enrollment.", ex);
        }
    }

    @Override
    public void updateStatus(long userId, BiometricStatus status) {
        String sql = "UPDATE biometric_enrollments SET status = ? WHERE user_id = ?";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setLong(2, userId);
            ps.executeUpdate();
        } catch (SQLException ex) {
            throw new DaoException("Failed to update SecureID status.", ex);
        }
    }

    private BiometricEnrollment mapRow(ResultSet rs) throws SQLException {
        BiometricEnrollment b = new BiometricEnrollment();
        b.setId(rs.getLong("id"));
        b.setUserId(rs.getLong("user_id"));
        b.setTemplateTokenHash(rs.getString("template_token_hash"));
        b.setEnrolledLabel(rs.getString("enrolled_label"));
        b.setStatus(BiometricStatus.valueOf(rs.getString("status")));
        b.setEnrolledAt(JdbcHelper.toLocalDateTime(rs.getTimestamp("enrolled_at")));
        b.setUpdatedAt(JdbcHelper.toLocalDateTime(rs.getTimestamp("updated_at")));
        return b;
    }
}
