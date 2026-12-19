package com.bank.service;

import com.bank.dao.AuditLogDao;
import com.bank.dao.JdbcAuditLogDao;
import com.bank.dao.JdbcSystemSettingsDao;
import com.bank.dao.SystemSettingsDao;
import com.bank.model.AuditLog;
import com.bank.model.Role;
import com.bank.model.SystemSettings;
import com.bank.model.User;
import com.bank.util.BusinessException;
import com.bank.util.MoneyUtil;
import com.bank.util.SessionManager;
import com.bank.util.ValidationUtil;

import java.math.BigDecimal;

/**
 * Loads, caches, validates, and persists configurable system settings in MySQL.
 */
public class SystemSettingsService {

    private final SystemSettingsDao settingsDao;
    private final AuditLogDao auditLogDao;
    private volatile SystemSettings cachedSettings;

    public SystemSettingsService() {
        this(new JdbcSystemSettingsDao(), new JdbcAuditLogDao());
    }

    public SystemSettingsService(SystemSettingsDao settingsDao, AuditLogDao auditLogDao) {
        this.settingsDao = settingsDao;
        this.auditLogDao = auditLogDao;
    }

    /**
     * Returns the current system settings, loading from database on first access.
     */
    public SystemSettings getSettings() {
        SystemSettings current = cachedSettings;
        if (current == null) {
            current = reload();
        }
        return current;
    }

    /**
     * Reloads settings from persistence and applies session timeout to SessionManager.
     */
    public synchronized SystemSettings reload() {
        settingsDao.seedDefaultsIfAbsent(SystemSettings.defaults().toMap());
        SystemSettings loaded = SystemSettings.fromMap(settingsDao.loadAll());
        this.cachedSettings = loaded;
        SessionManager.setSessionTimeoutMinutes(loaded.getSessionTimeoutMinutes());
        return loaded;
    }

    /**
     * Validates and saves system settings (Administrator only) and logs the change.
     */
    public SystemSettings updateSettings(SystemSettings candidate) {
        User actor = SessionManager.requireRole(Role.ADMIN);
        validateSettings(candidate);

        settingsDao.saveAll(candidate.toMap(), actor.getId());
        this.cachedSettings = candidate;
        SessionManager.setSessionTimeoutMinutes(candidate.getSessionTimeoutMinutes());

        auditLogDao.create(new AuditLog(actor.getId(), "SYSTEM_SETTINGS_UPDATED", "SYSTEM_SETTINGS", null,
                String.format("Updated settings: bank='%s', timeout=%d min, minPass=%d, maxLoginAttempts=%d, "
                                + "deposit=[%s..%s], withdraw=[%s..%s], transfer=[%s..%s]",
                        candidate.getBankName(),
                        candidate.getSessionTimeoutMinutes(),
                        candidate.getPasswordMinLength(),
                        candidate.getMaxLoginAttempts(),
                        MoneyUtil.formatEtb(candidate.getMinDeposit()),
                        MoneyUtil.formatEtb(candidate.getMaxDeposit()),
                        MoneyUtil.formatEtb(candidate.getMinWithdrawal()),
                        MoneyUtil.formatEtb(candidate.getMaxWithdrawal()),
                        MoneyUtil.formatEtb(candidate.getMinTransfer()),
                        MoneyUtil.formatEtb(candidate.getMaxTransfer()))));
        return candidate;
    }

    private void validateSettings(SystemSettings s) {
        if (s == null) {
            throw new BusinessException("Settings payload is required.");
        }
        s.setBankName(ValidationUtil.requireNonBlank(s.getBankName(), "Bank name"));
        s.setBankContact(ValidationUtil.requireNonBlank(s.getBankContact(), "Bank contact information"));
        s.setBankAddress(ValidationUtil.requireNonBlank(s.getBankAddress(), "Bank address"));
        s.setAppName(ValidationUtil.requireNonBlank(s.getAppName(), "Application name"));
        s.setAppVersion(ValidationUtil.requireNonBlank(s.getAppVersion(), "Application version"));
        s.setCurrencyDisplay(ValidationUtil.requireNonBlank(s.getCurrencyDisplay(), "Currency display"));

        s.setMinDeposit(MoneyUtil.requirePositive(s.getMinDeposit()));
        s.setMaxDeposit(MoneyUtil.requirePositive(s.getMaxDeposit()));
        if (s.getMinDeposit().compareTo(s.getMaxDeposit()) > 0) {
            throw new BusinessException("Minimum deposit cannot exceed maximum deposit.");
        }

        s.setMinWithdrawal(MoneyUtil.requirePositive(s.getMinWithdrawal()));
        s.setMaxWithdrawal(MoneyUtil.requirePositive(s.getMaxWithdrawal()));
        if (s.getMinWithdrawal().compareTo(s.getMaxWithdrawal()) > 0) {
            throw new BusinessException("Minimum withdrawal cannot exceed maximum withdrawal.");
        }

        s.setMinTransfer(MoneyUtil.requirePositive(s.getMinTransfer()));
        s.setMaxTransfer(MoneyUtil.requirePositive(s.getMaxTransfer()));
        if (s.getMinTransfer().compareTo(s.getMaxTransfer()) > 0) {
            throw new BusinessException("Minimum transfer cannot exceed maximum transfer.");
        }

        if (s.getSessionTimeoutMinutes() < 1 || s.getSessionTimeoutMinutes() > 1440) {
            throw new BusinessException("Session timeout must be between 1 and 1440 minutes.");
        }
        if (s.getPasswordMinLength() < 8 || s.getPasswordMinLength() > 64) {
            throw new BusinessException("Minimum password length must be between 8 and 64 characters.");
        }
        if (s.getMaxLoginAttempts() < 1 || s.getMaxLoginAttempts() > 20) {
            throw new BusinessException("Max login attempts must be between 1 and 20.");
        }
    }

    public static void validateAmountWithinLimit(BigDecimal amount, BigDecimal min, BigDecimal max, String label) {
        if (min != null && amount.compareTo(min) < 0) {
            throw new BusinessException(label + " amount must be at least " + MoneyUtil.formatEtb(min) + ".");
        }
        if (max != null && amount.compareTo(max) > 0) {
            throw new BusinessException(label + " amount exceeds the configured limit of " + MoneyUtil.formatEtb(max) + ".");
        }
    }
}
