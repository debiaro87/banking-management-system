package com.bank.dao;

import com.bank.config.DatabaseConnection;
import com.bank.model.BackupRecord;
import com.bank.model.BackupStatus;
import com.bank.model.BackupType;
import com.bank.util.AppLogger;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC persistence for database backup and restore audit history.
 */
public class JdbcBackupDao implements BackupDao {

    private static final Logger LOG = AppLogger.getLogger(JdbcBackupDao.class);
    private final ConnectionProvider connectionProvider;

    public JdbcBackupDao() {
        this(DatabaseConnection::getConnection);
    }

    public JdbcBackupDao(ConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    @Override
    public BackupRecord create(BackupRecord record) {
        String sql = "INSERT INTO backup_history (file_name, file_path, backup_type, status, checksum, details, performed_by) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, record.getFileName());
            ps.setString(2, record.getFilePath());
            ps.setString(3, record.getBackupType().name());
            ps.setString(4, record.getStatus().name());
            if (record.getChecksum() == null) {
                ps.setNull(5, Types.VARCHAR);
            } else {
                ps.setString(5, record.getChecksum());
            }
            if (record.getDetails() == null) {
                ps.setNull(6, Types.VARCHAR);
            } else {
                ps.setString(6, record.getDetails());
            }
            ps.setLong(7, record.getPerformedBy());
            ps.executeUpdate();
            record.setId(JdbcHelper.extractGeneratedId(ps));
            return record;
        } catch (SQLException ex) {
            if ("42S02".equals(ex.getSQLState())) {
                LOG.log(Level.WARNING, "backup_history table not created yet; skipping history record.");
                return record;
            }
            throw new DaoException("Failed to record backup history.", ex);
        }
    }

    @Override
    public List<BackupRecord> findAll() {
        String sql = "SELECT b.id, b.file_name, b.file_path, b.backup_type, b.status, b.checksum, b.details, "
                + "b.performed_by, u.username AS performed_by_username, b.created_at "
                + "FROM backup_history b "
                + "INNER JOIN users u ON b.performed_by = u.id "
                + "ORDER BY b.created_at DESC, b.id DESC LIMIT 200";
        List<BackupRecord> list = new ArrayList<>();
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                BackupRecord r = new BackupRecord();
                r.setId(rs.getLong("id"));
                r.setFileName(rs.getString("file_name"));
                r.setFilePath(rs.getString("file_path"));
                r.setBackupType(BackupType.valueOf(rs.getString("backup_type")));
                r.setStatus(BackupStatus.valueOf(rs.getString("status")));
                r.setChecksum(rs.getString("checksum"));
                r.setDetails(rs.getString("details"));
                r.setPerformedBy(rs.getLong("performed_by"));
                r.setPerformedByUsername(rs.getString("performed_by_username"));
                r.setCreatedAt(JdbcHelper.toLocalDateTime(rs.getTimestamp("created_at")));
                list.add(r);
            }
            return list;
        } catch (SQLException ex) {
            if ("42S02".equals(ex.getSQLState())) {
                return list;
            }
            throw new DaoException("Failed to fetch backup history.", ex);
        }
    }
}
