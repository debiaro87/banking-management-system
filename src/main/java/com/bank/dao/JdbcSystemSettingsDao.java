package com.bank.dao;

import com.bank.config.DatabaseConnection;
import com.bank.model.SystemSettings;
import com.bank.util.AppLogger;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC persistence for system_settings key-value configuration.
 */
public class JdbcSystemSettingsDao implements SystemSettingsDao {

    private static final Logger LOG = AppLogger.getLogger(JdbcSystemSettingsDao.class);
    private final ConnectionProvider connectionProvider;

    public JdbcSystemSettingsDao() {
        this(DatabaseConnection::getConnection);
    }

    public JdbcSystemSettingsDao(ConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    @Override
    public Map<String, String> loadAll() {
        String sql = "SELECT setting_key, setting_value FROM system_settings";
        Map<String, String> map = new LinkedHashMap<>();
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                map.put(rs.getString("setting_key"), rs.getString("setting_value"));
            }
            return map;
        } catch (SQLException ex) {
            if ("42S02".equals(ex.getSQLState())) {
                LOG.log(Level.WARNING, "system_settings table not created yet; using default settings.");
                return map;
            }
            throw new DaoException("Failed to load system settings.", ex);
        }
    }

    @Override
    public void saveAll(Map<String, String> settings, Long updatedByUserId) {
        String sql = "INSERT INTO system_settings (setting_key, setting_value, category, updated_by) "
                + "VALUES (?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE setting_value = VALUES(setting_value), updated_by = VALUES(updated_by)";
        try (Connection conn = connectionProvider.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                for (Map.Entry<String, String> entry : settings.entrySet()) {
                    ps.setString(1, entry.getKey());
                    ps.setString(2, entry.getValue());
                    ps.setString(3, SystemSettings.categoryForKey(entry.getKey()));
                    JdbcHelper.setNullableLong(ps, 4, updatedByUserId);
                    ps.addBatch();
                }
                ps.executeBatch();
                conn.commit();
            } catch (SQLException ex) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                throw ex;
            } finally {
                try {
                    conn.setAutoCommit(originalAutoCommit);
                } catch (SQLException ignored) {
                }
            }
        } catch (SQLException ex) {
            throw new DaoException("Failed to save system settings.", ex);
        }
    }

    @Override
    public void seedDefaultsIfAbsent(Map<String, String> defaults) {
        String sql = "INSERT IGNORE INTO system_settings (setting_key, setting_value, category) VALUES (?, ?, ?)";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (Map.Entry<String, String> entry : defaults.entrySet()) {
                ps.setString(1, entry.getKey());
                ps.setString(2, entry.getValue());
                ps.setString(3, SystemSettings.categoryForKey(entry.getKey()));
                ps.addBatch();
            }
            ps.executeBatch();
        } catch (SQLException ex) {
            if ("42S02".equals(ex.getSQLState())) {
                LOG.log(Level.WARNING, "system_settings table not created yet; skipping default seed.");
                return;
            }
            throw new DaoException("Failed to seed default system settings.", ex);
        }
    }
}
