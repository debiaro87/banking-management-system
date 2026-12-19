package com.bank.service;

import com.bank.dao.AuditLogDao;
import com.bank.dao.BiometricEnrollmentDao;
import com.bank.dao.CustomerDao;
import com.bank.dao.JdbcAuditLogDao;
import com.bank.dao.JdbcBiometricEnrollmentDao;
import com.bank.dao.JdbcCustomerDao;
import com.bank.dao.JdbcLoginHistoryDao;
import com.bank.dao.JdbcSystemSettingsDao;
import com.bank.dao.JdbcUserDao;
import com.bank.dao.LoginHistoryDao;
import com.bank.dao.UserDao;
import com.bank.model.AuditLog;
import com.bank.model.AuthMethod;
import com.bank.model.BiometricEnrollment;
import com.bank.model.BiometricStatus;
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
import com.bank.util.SessionManager;
import com.bank.util.ValidationUtil;

import java.util.Optional;

/**
 * BMS SecureID — Simulated Biometric Authentication Service.
 * Clearly operates as a software simulation: does NOT capture real fingerprint images
 * and does NOT substitute user passwords.
 */
public class SecureIdService {

    private final UserDao userDao;
    private final CustomerDao customerDao;
    private final BiometricEnrollmentDao enrollmentDao;
    private final LoginHistoryDao loginHistoryDao;
    private final AuditLogDao auditLogDao;
    private final SystemSettingsService settingsService;
    private final BiometricVerifier verifier;

    public SecureIdService() {
        this(new JdbcUserDao(), new JdbcCustomerDao(), new JdbcBiometricEnrollmentDao(),
                new JdbcLoginHistoryDao(), new JdbcAuditLogDao(),
                new SystemSettingsService(new JdbcSystemSettingsDao(), new JdbcAuditLogDao()),
                new BiometricVerifier.SimulatedBiometricVerifier());
    }

    public SecureIdService(UserDao userDao, CustomerDao customerDao, BiometricEnrollmentDao enrollmentDao,
                           LoginHistoryDao loginHistoryDao, AuditLogDao auditLogDao,
                           SystemSettingsService settingsService, BiometricVerifier verifier) {
        this.userDao = userDao;
        this.customerDao = customerDao;
        this.enrollmentDao = enrollmentDao;
        this.loginHistoryDao = loginHistoryDao;
        this.auditLogDao = auditLogDao;
        this.settingsService = settingsService;
        this.verifier = verifier;
    }

    /**
     * Enrolls the currently authenticated user in BMS SecureID (simulated).
     * Rejects duplicate active enrollments. Returns the generated simulated verification code
     * so the user can test simulated matching or mismatching.
     */
    public String enrollCurrentUser(String label) {
        User current = SessionManager.requireAuthenticatedUser();
        String cleanLabel = ValidationUtil.requireNonBlank(label, "Biometric enrollment label");

        Optional<BiometricEnrollment> existing = enrollmentDao.findByUserId(current.getId());
        if (existing.isPresent() && existing.get().getStatus() == BiometricStatus.ACTIVE) {
            throw new BusinessException("BMS SecureID is already actively enrolled for '" + current.getUsername() + "'.");
        }

        String simToken = verifier.generateEnrollmentToken();
        BiometricEnrollment enrollment = new BiometricEnrollment();
        enrollment.setUserId(current.getId());
        enrollment.setTemplateTokenHash(PasswordUtil.hashPassword(simToken));
        enrollment.setEnrolledLabel(cleanLabel + " (Simulated)");
        enrollment.setStatus(BiometricStatus.ACTIVE);
        enrollmentDao.upsert(enrollment);

        auditLogDao.create(new AuditLog(current.getId(), "SECURE_ID_ENROLLED", "BIOMETRIC", current.getId(),
                "Enrolled simulated BMS SecureID (" + enrollment.getEnrolledLabel() + ")"));
        return simToken;
    }

    /**
     * Disables BMS SecureID enrollment for the currently authenticated user.
     */
    public void disableCurrentUserEnrollment() {
        User current = SessionManager.requireAuthenticatedUser();
        BiometricEnrollment existing = enrollmentDao.findByUserId(current.getId())
                .orElseThrow(() -> new BusinessException("No BMS SecureID enrollment found for your account."));
        if (existing.getStatus() == BiometricStatus.DISABLED) {
            throw new BusinessException("BMS SecureID is already disabled.");
        }
        enrollmentDao.updateStatus(current.getId(), BiometricStatus.DISABLED);
        auditLogDao.create(new AuditLog(current.getId(), "SECURE_ID_DISABLED", "BIOMETRIC", current.getId(),
                "Disabled simulated BMS SecureID enrollment"));
    }

    public Optional<BiometricEnrollment> getCurrentUserEnrollment() {
        User current = SessionManager.requireAuthenticatedUser();
        return enrollmentDao.findByUserId(current.getId());
    }

    /**
     * Performs simulated biometric verification for the specified username.
     * Enforces enrollment status, user active status, failed attempt limits, and customer profile checks.
     *
     * @param username target username entered by user
     * @param simulatedMatch true when the simulated fingerprint scan matches; false to simulate mismatch
     */
    public User authenticateWithSimulatedScan(String username, boolean simulatedMatch) {
        String cleanUsername = ValidationUtil.requireNonBlank(username, "Username");
        SystemSettings settings = settingsService.getSettings();

        Optional<User> userOpt = userDao.findByUsername(cleanUsername);
        if (userOpt.isEmpty()) {
            recordHistory(null, cleanUsername, LoginResult.FAILED, "Unknown username (SecureID Demo)");
            auditLogDao.create(new AuditLog(null, "SECURE_ID_LOGIN_FAILED", "USER", null,
                    "Simulated SecureID failed for unknown username: " + cleanUsername));
            throw new BusinessException("Simulated biometric verification failed: user not found or not enrolled.");
        }

        User user = userOpt.get();

        int recentFailures = loginHistoryDao.countRecentConsecutiveFailures(
                cleanUsername, settings.getMaxLoginAttempts());
        if (recentFailures >= settings.getMaxLoginAttempts()) {
            recordHistory(user.getId(), cleanUsername, LoginResult.BLOCKED, "Max login attempts exceeded");
            auditLogDao.create(new AuditLog(user.getId(), "SECURE_ID_LOGIN_BLOCKED", "USER", user.getId(),
                    "Blocked SecureID attempt due to exceeded failed login attempts"));
            throw new BusinessException("Account temporarily locked due to too many failed attempts. Contact an administrator.");
        }

        if (user.getStatus() != UserStatus.ACTIVE) {
            recordHistory(user.getId(), cleanUsername, LoginResult.BLOCKED, "User account is inactive");
            auditLogDao.create(new AuditLog(user.getId(), "SECURE_ID_LOGIN_BLOCKED", "USER", user.getId(),
                    "Inactive user attempted simulated SecureID login"));
            throw new BusinessException("Your user account is inactive. Please contact an administrator.");
        }

        Optional<BiometricEnrollment> enrollOpt = enrollmentDao.findByUserId(user.getId());
        if (enrollOpt.isEmpty() || enrollOpt.get().getStatus() != BiometricStatus.ACTIVE) {
            recordHistory(user.getId(), cleanUsername, LoginResult.FAILED, "SecureID not enrolled or disabled");
            auditLogDao.create(new AuditLog(user.getId(), "SECURE_ID_LOGIN_FAILED", "USER", user.getId(),
                    "Simulated SecureID attempted without active enrollment"));
            throw new BusinessException("BMS SecureID is not actively enrolled for '" + cleanUsername
                    + "'. Sign in with password and enroll first.");
        }

        if (!simulatedMatch) {
            recordHistory(user.getId(), cleanUsername, LoginResult.FAILED, "Simulated fingerprint mismatch");
            auditLogDao.create(new AuditLog(user.getId(), "SECURE_ID_LOGIN_FAILED", "USER", user.getId(),
                    "Simulated fingerprint scan did not match for '" + cleanUsername + "'"));
            throw new BusinessException("Simulated fingerprint verification failed (scan mismatch).");
        }

        Long customerId = null;
        if (user.getRole() == Role.CUSTOMER) {
            Customer customer = customerDao.findByUserId(user.getId())
                    .orElseThrow(() -> new BusinessException("Customer profile is not linked to this login."));
            if (customer.getStatus() != CustomerStatus.ACTIVE) {
                recordHistory(user.getId(), cleanUsername, LoginResult.BLOCKED, "Customer profile inactive");
                throw new BusinessException("Your customer profile is inactive. Please contact support.");
            }
            customerId = customer.getId();
        }

        LoginHistoryEntry entry = recordHistory(user.getId(), cleanUsername, LoginResult.SUCCESS, null);
        SessionManager.login(user, customerId, entry.getId() > 0 ? entry.getId() : null,
                settings.getSessionTimeoutMinutes());
        auditLogDao.create(new AuditLog(user.getId(), "SECURE_ID_LOGIN_SUCCESS", "USER", user.getId(),
                "Authenticated via BMS SecureID (Simulated) with role " + user.getRole()));
        return user;
    }

    private LoginHistoryEntry recordHistory(Long userId, String username, LoginResult result, String reason) {
        LoginHistoryEntry entry = new LoginHistoryEntry();
        entry.setUserId(userId);
        entry.setUsername(username);
        entry.setAuthMethod(AuthMethod.SECURE_ID_DEMO);
        entry.setLoginResult(result);
        entry.setFailureReason(reason);
        return loginHistoryDao.recordLogin(entry);
    }
}
