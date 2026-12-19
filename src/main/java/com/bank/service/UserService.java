package com.bank.service;

import com.bank.dao.AuditLogDao;
import com.bank.dao.JdbcAuditLogDao;
import com.bank.dao.JdbcSystemSettingsDao;
import com.bank.dao.JdbcUserDao;
import com.bank.dao.UserDao;
import com.bank.model.AuditLog;
import com.bank.model.Role;
import com.bank.model.SystemSettings;
import com.bank.model.User;
import com.bank.model.UserStatus;
import com.bank.util.BusinessException;
import com.bank.util.PasswordUtil;
import com.bank.util.SessionManager;
import com.bank.util.ValidationUtil;

import java.util.List;

/**
 * Service for administrator-controlled user management.
 * All administrative write operations enforce Role.ADMIN in the service layer.
 */
public class UserService {

    private final UserDao userDao;
    private final AuditLogDao auditLogDao;
    private final SystemSettingsService settingsService;

    public UserService() {
        this(new JdbcUserDao(), new JdbcAuditLogDao(),
                new SystemSettingsService(new JdbcSystemSettingsDao(), new JdbcAuditLogDao()));
    }

    public UserService(UserDao userDao, AuditLogDao auditLogDao) {
        this(userDao, auditLogDao, new SystemSettingsService(new JdbcSystemSettingsDao(), auditLogDao));
    }

    public UserService(UserDao userDao, AuditLogDao auditLogDao, SystemSettingsService settingsService) {
        this.userDao = userDao;
        this.auditLogDao = auditLogDao;
        this.settingsService = settingsService;
    }

    /**
     * Creates a new staff or system user (Administrator only).
     */
    public User createUser(String username, String plainPassword, Role role, UserStatus status) {
        User actor = SessionManager.requireRole(Role.ADMIN);
        if (role == null) {
            throw new BusinessException("Role is required.");
        }
        String validUsername = ValidationUtil.validateUsername(username);
        SystemSettings settings = settingsService.getSettings();
        ValidationUtil.validatePasswordStrength(plainPassword,
                settings.getPasswordMinLength(), settings.isPasswordRequireSpecial());

        if (userDao.findByUsername(validUsername).isPresent()) {
            throw new BusinessException("Username '" + validUsername + "' already exists.");
        }

        User user = new User();
        user.setUsername(validUsername);
        user.setPasswordHash(PasswordUtil.hashPassword(plainPassword));
        user.setRole(role);
        user.setStatus(status == null ? UserStatus.ACTIVE : status);

        User created = userDao.create(user);
        auditLogDao.create(new AuditLog(actor.getId(), "USER_CREATED", "USER", created.getId(),
                "Created user '" + created.getUsername() + "' with role " + created.getRole()));
        return created;
    }

    /**
     * Searches users (Administrator only).
     */
    public List<User> searchUsers(String keyword, Role role, UserStatus status) {
        SessionManager.requireRole(Role.ADMIN);
        return userDao.search(keyword, role, status);
    }

    /**
     * Updates a user's role and active/inactive status (Administrator only).
     */
    public void updateUserRoleAndStatus(long targetUserId, Role newRole, UserStatus newStatus) {
        User actor = SessionManager.requireRole(Role.ADMIN);
        if (newRole == null || newStatus == null) {
            throw new BusinessException("Role and status are required.");
        }

        User target = userDao.findById(targetUserId)
                .orElseThrow(() -> new BusinessException("User record not found."));

        if (target.getId() == actor.getId() && newStatus == UserStatus.INACTIVE) {
            throw new BusinessException("Administrators cannot deactivate their own active account.");
        }
        if (target.getId() == actor.getId() && newRole != Role.ADMIN) {
            throw new BusinessException("Administrators cannot remove their own ADMIN role.");
        }

        userDao.updateRoleAndStatus(targetUserId, newRole, newStatus);
        auditLogDao.create(new AuditLog(actor.getId(), "USER_UPDATED", "USER", targetUserId,
                "Updated user '" + target.getUsername() + "' to role=" + newRole + ", status=" + newStatus));
    }

    /**
     * Resets a user's password (Administrator only).
     */
    public void resetUserPassword(long targetUserId, String newPlainPassword) {
        User actor = SessionManager.requireRole(Role.ADMIN);
        SystemSettings settings = settingsService.getSettings();
        ValidationUtil.validatePasswordStrength(newPlainPassword,
                settings.getPasswordMinLength(), settings.isPasswordRequireSpecial());

        User target = userDao.findById(targetUserId)
                .orElseThrow(() -> new BusinessException("User record not found."));

        userDao.updatePasswordHash(targetUserId, PasswordUtil.hashPassword(newPlainPassword));
        auditLogDao.create(new AuditLog(actor.getId(), "USER_PASSWORD_RESET", "USER", targetUserId,
                "Administrator reset password for user '" + target.getUsername() + "'"));
    }

    public long countAllUsers() {
        SessionManager.requireRole(Role.ADMIN, Role.MANAGER);
        return userDao.countAll();
    }

    public long countUsersByRole(Role role) {
        SessionManager.requireRole(Role.ADMIN, Role.MANAGER);
        return userDao.countByRole(role);
    }
}
