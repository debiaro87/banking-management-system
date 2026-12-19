package com.bank.dao;

import com.bank.config.DatabaseConnection;
import com.bank.model.AuditLog;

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

/**
 * JDBC implementation of AuditLogDao.
 */
public class JdbcAuditLogDao implements AuditLogDao {

    private final ConnectionProvider connectionProvider;

    public JdbcAuditLogDao() {
        this(DatabaseConnection::getConnection);
    }

    public JdbcAuditLogDao(ConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    @Override
    public AuditLog create(AuditLog log) {
        try (Connection conn = connectionProvider.getConnection()) {
            return createWithConnection(log, conn);
        } catch (SQLException ex) {
            throw new DaoException("Failed to write audit log.", ex);
        }
    }

    @Override
    public AuditLog create(AuditLog log, TransactionContext context) {
        try {
            return createWithConnection(log, JdbcHelper.extractConnection(context));
        } catch (SQLException ex) {
            throw new DaoException("Failed to write audit log within transaction.", ex);
        }
    }

    private AuditLog createWithConnection(AuditLog log, Connection conn) throws SQLException {
        String sql = "INSERT INTO audit_logs (user_id, action, entity_type, entity_id, details) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            JdbcHelper.setNullableLong(ps, 1, log.getUserId());
            ps.setString(2, log.getAction());
            ps.setString(3, log.getEntityType());
            JdbcHelper.setNullableLong(ps, 4, log.getEntityId());
            if (log.getDetails() == null) {
                ps.setNull(5, Types.VARCHAR);
            } else {
                ps.setString(5, log.getDetails());
            }
            ps.executeUpdate();
            log.setId(JdbcHelper.extractGeneratedId(ps));
            return log;
        }
    }

    @Override
    public List<AuditLog> search(String keyword, String entityType, LocalDate startDate, LocalDate endDate) {
        StringBuilder sql = new StringBuilder(
                "SELECT a.id, a.user_id, a.action, a.entity_type, a.entity_id, a.details, a.created_at, u.username "
                        + "FROM audit_logs a "
                        + "LEFT JOIN users u ON a.user_id = u.id "
                        + "WHERE 1=1");
        List<Object> params = new ArrayList<>();

        if (keyword != null && !keyword.trim().isEmpty()) {
            sql.append(" AND (a.action LIKE ? OR a.details LIKE ? OR u.username LIKE ?)");
            String pattern = "%" + keyword.trim() + "%";
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }
        if (entityType != null && !entityType.trim().isEmpty() && !"ALL".equalsIgnoreCase(entityType.trim())) {
            sql.append(" AND a.entity_type = ?");
            params.add(entityType.trim());
        }
        if (startDate != null) {
            sql.append(" AND a.created_at >= ?");
            params.add(Timestamp.valueOf(startDate.atStartOfDay()));
        }
        if (endDate != null) {
            sql.append(" AND a.created_at <= ?");
            params.add(Timestamp.valueOf(endDate.atTime(LocalTime.MAX)));
        }

        sql.append(" ORDER BY a.created_at DESC, a.id DESC LIMIT 500");

        List<AuditLog> logs = new ArrayList<>();
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    AuditLog log = new AuditLog();
                    log.setId(rs.getLong("id"));
                    log.setUserId(JdbcHelper.getNullableLong(rs, "user_id"));
                    log.setAction(rs.getString("action"));
                    log.setEntityType(rs.getString("entity_type"));
                    log.setEntityId(JdbcHelper.getNullableLong(rs, "entity_id"));
                    log.setDetails(rs.getString("details"));
                    log.setCreatedAt(JdbcHelper.toLocalDateTime(rs.getTimestamp("created_at")));
                    log.setUsername(rs.getString("username"));
                    logs.add(log);
                }
            }
            return logs;
        } catch (SQLException ex) {
            throw new DaoException("Failed to search audit logs.", ex);
        }
    }
}
