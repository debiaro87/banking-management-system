package com.bank.service;

import com.bank.dao.AuditLogDao;
import com.bank.dao.CustomerDao;
import com.bank.dao.JdbcAuditLogDao;
import com.bank.dao.JdbcCustomerDao;
import com.bank.dao.JdbcLoginHistoryDao;
import com.bank.dao.JdbcSystemSettingsDao;
import com.bank.dao.JdbcTransactionRunner;
import com.bank.dao.JdbcUserDao;
import com.bank.dao.LoginHistoryDao;
import com.bank.dao.TransactionRunner;
import com.bank.dao.UserDao;
import com.bank.model.AuditLog;
import com.bank.model.AuthMethod;
import com.bank.model.Customer;
import com.bank.model.CustomerStatus;
import com.bank.model.LoginHistoryEntry;
import com.bank.model.LoginResult;
import com.bank.model.Role;
import com.bank.model.SystemSettings;
import com.bank.model.User;
import com.bank.model.UserStatus;
import com.bank.util.BusinessException;
import com.bank.util.PasswordUtil;
import com.bank.util.ReferenceGenerator;
import com.bank.util.SessionManager;
import com.bank.util.ValidationUtil;

import java.util.Optional;

/**
 * Handles user authentication, customer self-registration, password changes,
 * login history tracking, lockout enforcement, and logout.
 */
public class AuthService {

    private final UserDao userDao;
    private final CustomerDao customerDao;
    private final AuditLogDao auditLogDao;
    private final TransactionRunner transactionRunner;
    private final LoginHistoryDao loginHistoryDao;
    private final SystemSettingsService settingsService;

    public AuthService() {
        this(new JdbcUserDao(), new JdbcCustomerDao(), new JdbcAuditLogDao(), new JdbcTransactionRunner(),
                new JdbcLoginHistoryDao(),
                new SystemSettingsService(new JdbcSystemSettingsDao(), new JdbcAuditLogDao()));
    }

    public AuthService(UserDao userDao, CustomerDao customerDao, AuditLogDao auditLogDao,
                       TransactionRunner transactionRunner) {
        this(userDao, customerDao, auditLogDao, transactionRunner,
                new JdbcLoginHistoryDao(),
                new SystemSettingsService(new JdbcSystemSettingsDao(), auditLogDao));
    }

    public AuthService(UserDao userDao, CustomerDao customerDao, AuditLogDao auditLogDao,
                       TransactionRunner transactionRunner, LoginHistoryDao loginHistoryDao,
                       SystemSettingsService settingsService) {
        this.userDao = userDao;
        this.customerDao = customerDao;
        this.auditLogDao = auditLogDao;
        this.transactionRunner = transactionRunner;
        this.loginHistoryDao = loginHistoryDao;
        this.settingsService = settingsService;
    }

    /**
     * Authenticates a user with BCrypt password verification, tracks login history,
     * enforces configured failed attempt limits, and initializes SessionManager.
     */
    public User login(String username, String plainPassword) {
        String cleanUsername = ValidationUtil.requireNonBlank(username, "Username");
        if (plainPassword == null || plainPassword.isEmpty()) {
            throw new BusinessException("Password is required.");
        }

        SystemSettings settings = settingsService.getSettings();
        int recentFailures = loginHistoryDao.countRecentConsecutiveFailures(
                cleanUsername, settings.getMaxLoginAttempts());
        if (recentFailures >= settings.getMaxLoginAttempts()) {
            recordLoginAttempt(null, cleanUsername, LoginResult.BLOCKED, "Maximum failed login attempts exceeded");
            auditLogDao.create(new AuditLog(null, "LOGIN_BLOCKED", "USER", null,
                    "Blocked login for '" + cleanUsername + "' after " + recentFailures + " consecutive failures"));
            throw new BusinessException("Account temporarily locked due to too many failed login attempts ("
                    + settings.getMaxLoginAttempts() + "). Contact an administrator.");
        }

        Optional<User> userOpt = userDao.findByUsername(cleanUsername);
        if (userOpt.isEmpty()) {
            recordLoginAttempt(null, cleanUsername, LoginResult.FAILED, "Unknown username");
            auditLogDao.create(new AuditLog(null, "LOGIN_FAILED", "USER", null,
                    "Failed login attempt for unknown username: " + cleanUsername));
            throw new BusinessException("Invalid username or password.");
        }

        User user = userOpt.get();
        if (!PasswordUtil.verifyPassword(plainPassword, user.getPasswordHash())) {
            recordLoginAttempt(user.getId(), user.getUsername(), LoginResult.FAILED, "Incorrect password");
            auditLogDao.create(new AuditLog(user.getId(), "LOGIN_FAILED", "USER", user.getId(),
                    "Incorrect password for user: " + user.getUsername()));
            throw new BusinessException("Invalid username or password.");
        }

        if (user.getStatus() != UserStatus.ACTIVE) {
            recordLoginAttempt(user.getId(), user.getUsername(), LoginResult.BLOCKED, "User account is inactive");
            auditLogDao.create(new AuditLog(user.getId(), "LOGIN_BLOCKED", "USER", user.getId(),
                    "Inactive user attempted login: " + user.getUsername()));
            throw new BusinessException("Your user account is inactive. Please contact an administrator.");
        }

        Long customerId = null;
        if (user.getRole() == Role.CUSTOMER) {
            Customer customer = customerDao.findByUserId(user.getId())
                    .orElseThrow(() -> new BusinessException(
                            "Customer profile is not linked to this login. Contact support."));
            if (customer.getStatus() != CustomerStatus.ACTIVE) {
                recordLoginAttempt(user.getId(), user.getUsername(), LoginResult.BLOCKED, "Customer profile is inactive");
                throw new BusinessException("Your customer profile is inactive. Please contact support.");
            }
            customerId = customer.getId();
        }

        LoginHistoryEntry entry = recordLoginAttempt(user.getId(), user.getUsername(), LoginResult.SUCCESS, null);
        SessionManager.login(user, customerId, entry.getId() > 0 ? entry.getId() : null,
                settings.getSessionTimeoutMinutes());
        auditLogDao.create(new AuditLog(user.getId(), "LOGIN_SUCCESS", "USER", user.getId(),
                "User logged in with role " + user.getRole()));
        return user;
    }

    /**
     * Registers a new customer account with portal login atomically.
     */
    public Customer registerCustomer(String username, String plainPassword,
                                     String fullName, String phone, String email, String address) {
        SystemSettings settings = settingsService.getSettings();
        String validUsername = ValidationUtil.validateUsername(username);
        ValidationUtil.validatePasswordStrength(plainPassword,
                settings.getPasswordMinLength(), settings.isPasswordRequireSpecial());
        String validName = ValidationUtil.validateFullName(fullName);
        String validPhone = ValidationUtil.validatePhone(phone);
        String validEmail = ValidationUtil.validateOptionalEmail(email);
        String validAddress = ValidationUtil.validateAddress(address);

        if (userDao.findByUsername(validUsername).isPresent()) {
            throw new BusinessException("Username is already taken.");
        }
        if (customerDao.findByPhone(validPhone).isPresent()) {
            throw new BusinessException("A customer with this phone number already exists.");
        }
        if (validEmail != null && customerDao.findByEmail(validEmail).isPresent()) {
            throw new BusinessException("A customer with this email address already exists.");
        }

        return transactionRunner.runInTransaction(ctx -> {
            User user = new User();
            user.setUsername(validUsername);
            user.setPasswordHash(PasswordUtil.hashPassword(plainPassword));
            user.setRole(Role.CUSTOMER);
            user.setStatus(UserStatus.ACTIVE);
            User createdUser = userDao.create(user, ctx);

            Customer customer = new Customer();
            customer.setUserId(createdUser.getId());
            customer.setCustomerNumber(generateUniqueCustomerNumber());
            customer.setFullName(validName);
            customer.setPhone(validPhone);
            customer.setEmail(validEmail);
            customer.setAddress(validAddress);
            customer.setStatus(CustomerStatus.ACTIVE);
            Customer createdCustomer = customerDao.create(customer, ctx);

            auditLogDao.create(new AuditLog(createdUser.getId(), "CUSTOMER_REGISTERED", "CUSTOMER",
                    createdCustomer.getId(), "Self-registered customer " + createdCustomer.getCustomerNumber()), ctx);
            return createdCustomer;
        });
    }

    /**
     * Changes the password of the currently authenticated user after verifying current password.
     */
    public void changePassword(String currentPassword, String newPassword) {
        User currentUser = SessionManager.requireAuthenticatedUser();
        if (currentPassword == null || currentPassword.isEmpty()) {
            throw new BusinessException("Current password is required.");
        }
        User freshUser = userDao.findById(currentUser.getId())
                .orElseThrow(() -> new BusinessException("Authenticated user record not found."));

        if (!PasswordUtil.verifyPassword(currentPassword, freshUser.getPasswordHash())) {
            throw new BusinessException("Current password is incorrect.");
        }
        SystemSettings settings = settingsService.getSettings();
        ValidationUtil.validatePasswordStrength(newPassword,
                settings.getPasswordMinLength(), settings.isPasswordRequireSpecial());
        if (currentPassword.equals(newPassword)) {
            throw new BusinessException("New password must be different from your current password.");
        }

        String newHash = PasswordUtil.hashPassword(newPassword);
        userDao.updatePasswordHash(freshUser.getId(), newHash);
        freshUser.setPasswordHash(newHash);
        SessionManager.login(freshUser, SessionManager.getCurrentCustomerId(),
                SessionManager.getCurrentLoginHistoryId(), settings.getSessionTimeoutMinutes());

        auditLogDao.create(new AuditLog(freshUser.getId(), "PASSWORD_CHANGED", "USER", freshUser.getId(),
                "User changed their password"));
    }

    /**
     * Logs out the current user and clears the session.
     */
    public void logout() {
        logout(false);
    }

    public void logout(boolean dueToTimeout) {
        User current = SessionManager.getCurrentUser();
        Long loginHistoryId = SessionManager.getCurrentLoginHistoryId();
        String reason = dueToTimeout ? "SESSION_TIMEOUT" : "USER_LOGOUT";
        try {
            if (loginHistoryId != null) {
                loginHistoryDao.recordLogout(loginHistoryId, reason);
            }
            if (current != null) {
                auditLogDao.create(new AuditLog(current.getId(),
                        dueToTimeout ? "SESSION_EXPIRED" : "LOGOUT",
                        "USER", current.getId(),
                        dueToTimeout ? "Session expired due to inactivity" : "User logged out"));
            }
        } finally {
            SessionManager.logout();
        }
    }

    private LoginHistoryEntry recordLoginAttempt(Long userId, String username, LoginResult result, String reason) {
        LoginHistoryEntry entry = new LoginHistoryEntry();
        entry.setUserId(userId);
        entry.setUsername(username);
        entry.setAuthMethod(AuthMethod.PASSWORD);
        entry.setLoginResult(result);
        entry.setFailureReason(reason);
        return loginHistoryDao.recordLogin(entry);
    }

    private String generateUniqueCustomerNumber() {
        for (int i = 0; i < 10; i++) {
            String candidate = ReferenceGenerator.generateCustomerNumber();
            if (customerDao.findByCustomerNumber(candidate).isEmpty()) {
                return candidate;
            }
        }
        throw new BusinessException("Could not generate a unique customer number. Please retry.");
    }
}
