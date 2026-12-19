package com.bank.dao;

import com.bank.config.DatabaseConnection;
import com.bank.model.Notification;
import com.bank.util.AppLogger;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC implementation of NotificationDao.
 */
public class JdbcNotificationDao implements NotificationDao {

    private static final Logger LOG = AppLogger.getLogger(JdbcNotificationDao.class);
    private final ConnectionProvider connectionProvider;

    public JdbcNotificationDao() {
        this(DatabaseConnection::getConnection);
    }

    public JdbcNotificationDao(ConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    @Override
    public Notification create(Notification notification) {
        String sql = "INSERT INTO notifications (user_id, title, message, category, is_read, related_entity_type, related_entity_id) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, notification.getUserId());
            ps.setString(2, notification.getTitle());
            ps.setString(3, notification.getMessage());
            ps.setString(4, notification.getCategory());
            ps.setBoolean(5, notification.isRead());
            if (notification.getRelatedEntityType() == null) {
                ps.setNull(6, Types.VARCHAR);
            } else {
                ps.setString(6, notification.getRelatedEntityType());
            }
            JdbcHelper.setNullableLong(ps, 7, notification.getRelatedEntityId());
            ps.executeUpdate();
            notification.setId(JdbcHelper.extractGeneratedId(ps));
            return notification;
        } catch (SQLException ex) {
            if ("42S02".equals(ex.getSQLState())) {
                LOG.log(Level.WARNING, "notifications table not created yet; skipping notification insert.");
                return notification;
            }
            throw new DaoException("Failed to create notification.", ex);
        }
    }

    @Override
    public Optional<Notification> findById(long id) {
        String sql = "SELECT id, user_id, title, message, category, is_read, related_entity_type, related_entity_id, created_at, read_at "
                + "FROM notifications WHERE id = ?";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            if ("42S02".equals(ex.getSQLState())) {
                return Optional.empty();
            }
            throw new DaoException("Failed to fetch notification.", ex);
        }
    }

    @Override
    public List<Notification> findByUserId(long userId, boolean unreadOnly) {
        StringBuilder sql = new StringBuilder(
                "SELECT id, user_id, title, message, category, is_read, related_entity_type, related_entity_id, created_at, read_at "
                        + "FROM notifications WHERE user_id = ?");
        if (unreadOnly) {
            sql.append(" AND is_read = FALSE");
        }
        sql.append(" ORDER BY created_at DESC, id DESC LIMIT 200");

        List<Notification> list = new ArrayList<>();
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            ps.setLong(1, userId);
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
            throw new DaoException("Failed to load user notifications.", ex);
        }
    }

    @Override
    public long countUnreadByUserId(long userId) {
        String sql = "SELECT COUNT(*) FROM notifications WHERE user_id = ? AND is_read = FALSE";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        } catch (SQLException ex) {
            if ("42S02".equals(ex.getSQLState())) {
                return 0L;
            }
            throw new DaoException("Failed to count unread notifications.", ex);
        }
    }

    @Override
    public void markAsRead(long notificationId, long userId) {
        String sql = "UPDATE notifications SET is_read = TRUE, read_at = CURRENT_TIMESTAMP WHERE id = ? AND user_id = ?";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, notificationId);
            ps.setLong(2, userId);
            ps.executeUpdate();
        } catch (SQLException ex) {
            if ("42S02".equals(ex.getSQLState())) {
                return;
            }
            throw new DaoException("Failed to mark notification as read.", ex);
        }
    }

    @Override
    public void markAllAsRead(long userId) {
        String sql = "UPDATE notifications SET is_read = TRUE, read_at = CURRENT_TIMESTAMP WHERE user_id = ? AND is_read = FALSE";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.executeUpdate();
        } catch (SQLException ex) {
            if ("42S02".equals(ex.getSQLState())) {
                return;
            }
            throw new DaoException("Failed to mark all notifications as read.", ex);
        }
    }

    private Notification mapRow(ResultSet rs) throws SQLException {
        Notification n = new Notification();
        n.setId(rs.getLong("id"));
        n.setUserId(rs.getLong("user_id"));
        n.setTitle(rs.getString("title"));
        n.setMessage(rs.getString("message"));
        n.setCategory(rs.getString("category"));
        n.setRead(rs.getBoolean("is_read"));
        n.setRelatedEntityType(rs.getString("related_entity_type"));
        n.setRelatedEntityId(JdbcHelper.getNullableLong(rs, "related_entity_id"));
        n.setCreatedAt(JdbcHelper.toLocalDateTime(rs.getTimestamp("created_at")));
        n.setReadAt(JdbcHelper.toLocalDateTime(rs.getTimestamp("read_at")));
        return n;
    }
}
