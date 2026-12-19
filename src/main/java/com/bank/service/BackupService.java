package com.bank.service;

import com.bank.config.DatabaseConnection;
import com.bank.dao.AuditLogDao;
import com.bank.dao.BackupDao;
import com.bank.dao.ConnectionProvider;
import com.bank.dao.DaoException;
import com.bank.dao.JdbcAuditLogDao;
import com.bank.dao.JdbcBackupDao;
import com.bank.model.AuditLog;
import com.bank.model.BackupRecord;
import com.bank.model.BackupStatus;
import com.bank.model.BackupType;
import com.bank.model.BackupValidationResult;
import com.bank.model.Role;
import com.bank.model.User;
import com.bank.util.BusinessException;
import com.bank.util.SessionManager;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Administrator-only database backup and validated atomic recovery service.
 * Uses pure JDBC snapshots compatible with least-privilege database users (SELECT, INSERT, UPDATE)
 * and stores timestamped checksummed backups inside the configured backup folder.
 */
public class BackupService {

    private static final String HEADER_MAGIC = "-- BMS_BACKUP_V1";
    private static final DateTimeFormatter FILE_TS = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS");
    private static final List<String> BACKUP_TABLES = List.of(
            "users", "customers", "accounts", "transactions", "audit_logs",
            "system_settings", "biometric_enrollments");
    private static final List<String> REQUIRED_CORE_TABLES = List.of(
            "users", "customers", "accounts", "transactions");

    private final ConnectionProvider connectionProvider;
    private final BackupDao backupDao;
    private final AuditLogDao auditLogDao;
    private final Path backupDirectory;

    public BackupService() {
        this(
                DatabaseConnection::getConnection,
                new JdbcBackupDao(),
                new JdbcAuditLogDao(),
                Path.of(System.getenv("LOCALAPPDATA"),
                        "BankingManagementSystem",
                        "backups")
        );
    }

    public BackupService(ConnectionProvider connectionProvider, BackupDao backupDao,
                         AuditLogDao auditLogDao, Path backupDirectory) {
        this.connectionProvider = connectionProvider;
        this.backupDao = backupDao;
        this.auditLogDao = auditLogDao;
        this.backupDirectory = backupDirectory;
    }

    public Path getBackupDirectory() {
        return backupDirectory;
    }

    public List<BackupRecord> listBackupHistory() {
        SessionManager.requireRole(Role.ADMIN);
        return backupDao.findAll();
    }

    public List<Path> listBackupFiles() {
        SessionManager.requireRole(Role.ADMIN);
        if (!Files.exists(backupDirectory)) {
            return List.of();
        }
        try (var stream = Files.list(backupDirectory)) {
            return stream
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().endsWith(".sql"))
                    .sorted((a, b) -> b.getFileName().toString().compareTo(a.getFileName().toString()))
                    .toList();
        } catch (IOException ex) {
            throw new BusinessException("Could not list backup directory: " + ex.getMessage(), ex);
        }
    }

    /**
     * Creates a timestamped, SHA-256 checksummed SQL backup file inside the project backup folder.
     */
    public BackupRecord createBackup(BackupType type) {
        User actor = SessionManager.requireRole(Role.ADMIN);
        BackupType effectiveType = type == null ? BackupType.MANUAL : type;

        try {
            Files.createDirectories(backupDirectory);
            String prefix = effectiveType == BackupType.PRE_RESTORE ? "bms_prerestore_" : "bms_backup_";
            String fileName = prefix + LocalDateTime.now().format(FILE_TS) + ".sql";
            Path targetFile = backupDirectory.resolve(fileName);

            Map<String, Integer> rowCounts = new LinkedHashMap<>();
            StringBuilder sqlBody = new StringBuilder();

            try (Connection conn = connectionProvider.getConnection()) {
                for (String table : BACKUP_TABLES) {
                    if (!tableExists(conn, table)) {
                        continue;
                    }
                    int count = exportTableRows(conn, table, sqlBody);
                    rowCounts.put(table, count);
                }
            }

            String checksum = BiometricVerifier.SimulatedBiometricVerifier.sha256Hex(sqlBody.toString());
            StringBuilder countSummary = new StringBuilder();
            rowCounts.forEach((k, v) -> {
                if (!countSummary.isEmpty()) countSummary.append(",");
                countSummary.append(k).append("=").append(v);
            });

            String fullContent = HEADER_MAGIC + "\n"
                    + "-- CREATED_AT: " + LocalDateTime.now() + "\n"
                    + "-- TABLE_COUNTS: " + countSummary + "\n"
                    + "-- SHA256: " + checksum + "\n"
                    + sqlBody;

            Files.writeString(targetFile, fullContent, StandardCharsets.UTF_8);

            BackupRecord record = new BackupRecord();
            record.setFileName(fileName);
            record.setFilePath(targetFile.toAbsolutePath().toString());
            record.setBackupType(effectiveType);
            record.setStatus(BackupStatus.SUCCESS);
            record.setChecksum(checksum);
            record.setDetails("Rows: " + countSummary);
            record.setPerformedBy(actor.getId());
            record.setPerformedByUsername(actor.getUsername());
            record.setCreatedAt(LocalDateTime.now());

            BackupRecord saved = backupDao.create(record);
            auditLogDao.create(new AuditLog(actor.getId(), "DATABASE_BACKUP_CREATED", "BACKUP", saved.getId(),
                    "Created " + effectiveType + " backup " + fileName + " (" + countSummary + ")"));
            return saved;
        } catch (Exception ex) {
            BackupRecord failed = new BackupRecord();
            failed.setFileName("FAILED_" + LocalDateTime.now().format(FILE_TS) + ".sql");
            failed.setFilePath(backupDirectory.toAbsolutePath().toString());
            failed.setBackupType(effectiveType);
            failed.setStatus(BackupStatus.FAILED);
            failed.setDetails(ex.getMessage());
            failed.setPerformedBy(actor.getId());
            try {
                backupDao.create(failed);
            } catch (RuntimeException ignored) {
            }
            if (ex instanceof BusinessException be) {
                throw be;
            }
            throw new BusinessException("Database backup failed: " + ex.getMessage(), ex);
        }
    }

    /**
     * Validates backup file header, required tables, and SHA-256 integrity checksum before restoration.
     */
    public BackupValidationResult validateBackup(Path backupFile) {
        SessionManager.requireRole(Role.ADMIN);
        if (backupFile == null || !Files.exists(backupFile) || !Files.isRegularFile(backupFile)) {
            throw new BusinessException("Selected backup file does not exist.");
        }
        try {
            String content = Files.readString(backupFile, StandardCharsets.UTF_8).replace("\r\n", "\n");
            String[] lines = content.split("\n", 5);
            if (lines.length < 4 || !HEADER_MAGIC.equals(lines[0].trim())) {
                return new BackupValidationResult(false, backupFile.getFileName().toString(),
                        "-", "-", Map.of(), "Invalid backup header: missing BMS_BACKUP_V1 signature.");
            }

            String createdAt = extractHeaderValue(lines[1], "-- CREATED_AT:");
            String tableCountsRaw = extractHeaderValue(lines[2], "-- TABLE_COUNTS:");
            String expectedChecksum = extractHeaderValue(lines[3], "-- SHA256:");
            if (createdAt == null || tableCountsRaw == null || expectedChecksum == null) {
                return new BackupValidationResult(false, backupFile.getFileName().toString(),
                        "-", "-", Map.of(), "Corrupted backup metadata headers.");
            }

            String body = lines.length >= 5 ? lines[4] : "";
            String actualChecksum = BiometricVerifier.SimulatedBiometricVerifier.sha256Hex(body);
            if (!expectedChecksum.equalsIgnoreCase(actualChecksum)) {
                return new BackupValidationResult(false, backupFile.getFileName().toString(),
                        createdAt, expectedChecksum, Map.of(),
                        "Checksum verification failed: file may be corrupted or modified.");
            }

            Map<String, Integer> counts = parseTableCounts(tableCountsRaw);
            for (String core : REQUIRED_CORE_TABLES) {
                if (!counts.containsKey(core)) {
                    return new BackupValidationResult(false, backupFile.getFileName().toString(),
                            createdAt, expectedChecksum, counts,
                            "Backup is missing required core table: " + core);
                }
            }

            return new BackupValidationResult(true, backupFile.getFileName().toString(),
                    createdAt, expectedChecksum, counts,
                    "Backup verified (SHA-256 match). Tables: " + tableCountsRaw);
        } catch (IOException ex) {
            throw new BusinessException("Could not read backup file: " + ex.getMessage(), ex);
        }
    }

    /**
     * Restores a validated backup atomically after taking an automatic pre-restore safety backup.
     */
    public BackupRecord restoreBackup(Path backupFile) {
        User actor = SessionManager.requireRole(Role.ADMIN);
        BackupValidationResult validation = validateBackup(backupFile);
        if (!validation.isValid()) {
            throw new BusinessException("Backup validation failed: " + validation.getSummaryMessage());
        }

        // Protect current data before restoring
        BackupRecord preRestore = createBackup(BackupType.PRE_RESTORE);

        try {
            String content = Files.readString(backupFile, StandardCharsets.UTF_8).replace("\r\n", "\n");
            List<String> statements = parseSqlStatements(content);

            try (Connection conn = connectionProvider.getConnection()) {
                boolean origAutoCommit = conn.getAutoCommit();
                conn.setAutoCommit(false);
                try (Statement stmt = conn.createStatement()) {
                    for (String sql : statements) {
                        stmt.executeUpdate(sql);
                    }
                    conn.commit();
                } catch (SQLException ex) {
                    try {
                        conn.rollback();
                    } catch (SQLException rollbackEx) {
                        ex.addSuppressed(rollbackEx);
                    }
                    throw new DaoException("Database restore failed and rolled back cleanly.", ex);
                } finally {
                    try {
                        conn.setAutoCommit(origAutoCommit);
                    } catch (SQLException ignored) {
                    }
                }
            }

            BackupRecord restoreRecord = new BackupRecord();
            restoreRecord.setFileName(backupFile.getFileName().toString());
            restoreRecord.setFilePath(backupFile.toAbsolutePath().toString());
            restoreRecord.setBackupType(BackupType.RESTORE);
            restoreRecord.setStatus(BackupStatus.SUCCESS);
            restoreRecord.setChecksum(validation.getChecksum());
            restoreRecord.setDetails("Restored with pre-restore safety backup: " + preRestore.getFileName());
            restoreRecord.setPerformedBy(actor.getId());
            restoreRecord.setPerformedByUsername(actor.getUsername());
            restoreRecord.setCreatedAt(LocalDateTime.now());

            BackupRecord saved = backupDao.create(restoreRecord);
            auditLogDao.create(new AuditLog(actor.getId(), "DATABASE_RESTORED", "BACKUP", saved.getId(),
                    "Restored backup " + backupFile.getFileName()
                            + " (safety snapshot: " + preRestore.getFileName() + ")"));
            return saved;
        } catch (Exception ex) {
            if (ex instanceof BusinessException be) {
                throw be;
            }
            if (ex instanceof DaoException de) {
                throw de;
            }
            throw new BusinessException("Database restore failed: " + ex.getMessage(), ex);
        }
    }

    private boolean tableExists(Connection conn, String tableName) {
        try (PreparedStatement ps = conn.prepareStatement("SELECT 1 FROM " + tableName + " LIMIT 1")) {
            ps.executeQuery();
            return true;
        } catch (SQLException ex) {
            return false;
        }
    }

    private int exportTableRows(Connection conn, String tableName, StringBuilder out) throws SQLException {
        String orderCol = "system_settings".equals(tableName) ? "setting_key" : "id";
        String sql = "SELECT * FROM " + tableName + " ORDER BY " + orderCol + " ASC";
        int count = 0;
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            ResultSetMetaData meta = rs.getMetaData();
            int colCount = meta.getColumnCount();
            while (rs.next()) {
                count++;
                StringBuilder cols = new StringBuilder();
                StringBuilder vals = new StringBuilder();
                StringBuilder updates = new StringBuilder();
                for (int i = 1; i <= colCount; i++) {
                    String colName = meta.getColumnName(i);
                    if (i > 1) {
                        cols.append(", ");
                        vals.append(", ");
                    }
                    cols.append(colName);
                    vals.append(formatSqlLiteral(rs.getObject(i)));
                    if (!colName.equals(orderCol)) {
                        if (!updates.isEmpty()) {
                            updates.append(", ");
                        }
                        updates.append(colName).append(" = VALUES(").append(colName).append(")");
                    }
                }
                out.append("INSERT INTO ").append(tableName).append(" (").append(cols)
                   .append(") VALUES (").append(vals).append(")");
                if (!updates.isEmpty()) {
                    out.append(" ON DUPLICATE KEY UPDATE ").append(updates);
                }
                out.append(";\n");
            }
        }
        return count;
    }

    private String formatSqlLiteral(Object value) {
        if (value == null) {
            return "NULL";
        }
        if (value instanceof Boolean b) {
            return b ? "1" : "0";
        }
        if (value instanceof Number) {
            return value.toString();
        }
        String text = value.toString()
                .replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\r", "\\r")
                .replace("\n", "\\n");
        return "'" + text + "'";
    }

    private String extractHeaderValue(String line, String prefix) {
        String trimmed = line.trim();
        if (!trimmed.startsWith(prefix)) {
            return null;
        }
        return trimmed.substring(prefix.length()).trim();
    }

    private Map<String, Integer> parseTableCounts(String raw) {
        Map<String, Integer> map = new LinkedHashMap<>();
        if (raw.isEmpty()) {
            return map;
        }
        for (String pair : raw.split(",")) {
            String[] kv = pair.split("=");
            if (kv.length == 2) {
                map.put(kv[0].trim(), Integer.parseInt(kv[1].trim()));
            }
        }
        return map;
    }

    private List<String> parseSqlStatements(String content) {
        List<String> statements = new ArrayList<>();
        for (String line : content.split("\n")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("--")) {
                continue;
            }
            if (!trimmed.startsWith("INSERT INTO ")) {
                throw new BusinessException("Backup contains unsupported statement outside INSERT INTO.");
            }
            if (trimmed.endsWith(";")) {
                trimmed = trimmed.substring(0, trimmed.length() - 1);
            }
            statements.add(trimmed);
        }
        return statements;
    }
}
