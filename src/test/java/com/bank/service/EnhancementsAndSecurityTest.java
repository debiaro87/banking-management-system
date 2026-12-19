package com.bank.service;

import com.bank.dao.DaoException;
import com.bank.model.Account;
import com.bank.model.AccountActivityReportRow;
import com.bank.model.AccountStatus;
import com.bank.model.AccountType;
import com.bank.model.BackupValidationResult;
import com.bank.model.BankTransaction;
import com.bank.model.BiometricStatus;
import com.bank.model.Customer;
import com.bank.model.LoginHistoryEntry;
import com.bank.model.LoginResult;
import com.bank.model.Notification;
import com.bank.model.Role;
import com.bank.model.SystemSettings;
import com.bank.model.User;
import com.bank.model.UserStatus;
import com.bank.util.AuthorizationException;
import com.bank.util.BusinessException;
import com.bank.util.PasswordUtil;
import com.bank.util.SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EnhancementsAndSecurityTest {

    private InMemoryBankingStore store;
    private SystemSettingsService settingsService;
    private AuthService authService;
    private UserService userService;
    private CustomerService customerService;
    private AccountService accountService;
    private NotificationService notificationService;
    private TransactionService transactionService;
    private LoginHistoryService loginHistoryService;
    private ReportService reportService;
    private SecureIdService secureIdService;

    private User admin;
    private User teller;
    private User manager;
    private Customer cust1;
    private Customer cust2;
    private Account acct1;
    private Account acct2;
    private Account suspendedAcct;

    @BeforeEach
    void setUp() {
        SessionManager.logout();
        store = new InMemoryBankingStore();
        settingsService = new SystemSettingsService(store.asSystemSettingsDao(), store.asAuditLogDao());
        authService = new AuthService(store.asUserDao(), store.asCustomerDao(), store.asAuditLogDao(),
                store, store.asLoginHistoryDao(), settingsService);
        userService = new UserService(store.asUserDao(), store.asAuditLogDao(), settingsService);
        customerService = new CustomerService(store.asCustomerDao(), store.asUserDao(), store.asAuditLogDao(),
                store, settingsService);
        notificationService = new NotificationService(store.asNotificationDao(), store.asUserDao(), store.asAuditLogDao());
        accountService = new AccountService(store.asAccountDao(), store.asCustomerDao(), store.asTransactionDao(),
                store.asAuditLogDao(), store, notificationService);
        transactionService = new TransactionService(store.asAccountDao(), store.asTransactionDao(),
                store.asAuditLogDao(), store, settingsService, notificationService, store.asCustomerDao());
        loginHistoryService = new LoginHistoryService(store.asLoginHistoryDao());
        reportService = new ReportService(store.asTransactionDao(), store.asCustomerDao(), store.asAccountDao());
        secureIdService = new SecureIdService(store.asUserDao(), store.asCustomerDao(),
                store.asBiometricEnrollmentDao(), store.asLoginHistoryDao(), store.asAuditLogDao(),
                settingsService, new BiometricVerifier.SimulatedBiometricVerifier());

        admin = seedUser("admin1", "Admin@1234", Role.ADMIN, UserStatus.ACTIVE);
        teller = seedUser("teller1", "Teller@1234", Role.TELLER, UserStatus.ACTIVE);
        manager = seedUser("manager1", "Manager@1234", Role.MANAGER, UserStatus.ACTIVE);

        SessionManager.login(admin, null);
        cust1 = customerService.createCustomer("Abebe Bikila", "+251911000101", "a@demo.et", "Bole", "cust1", "Cust@1234");
        cust2 = customerService.createCustomer("Tigist Lemma", "+251911000102", "b@demo.et", "Yeka", "cust2", "Cust@1234");
        Customer cust3 = customerService.createCustomer("Dawit Tesfaye", "+251911000103", "c@demo.et", "Kirkos", null, null);

        acct1 = accountService.openAccount(cust1.getId(), AccountType.SAVINGS, new BigDecimal("20000.00"));
        acct2 = accountService.openAccount(cust2.getId(), AccountType.SAVINGS, new BigDecimal("18000.00"));
        suspendedAcct = accountService.openAccount(cust3.getId(), AccountType.SAVINGS, new BigDecimal("5000.00"));
        accountService.updateAccountStatus(suspendedAcct.getId(), AccountStatus.SUSPENDED);
        SessionManager.logout();
    }

    private User seedUser(String username, String pass, Role role, UserStatus status) {
        User u = new User();
        u.setUsername(username);
        u.setPasswordHash(PasswordUtil.hashPassword(pass));
        u.setRole(role);
        u.setStatus(status);
        return store.asUserDao().create(u);
    }

    @AfterEach
    void tearDown() {
        SessionManager.logout();
    }

    @Test
    void activeBalanceMetricExcludesSuspendedAccounts() {
        SessionManager.login(admin, null);
        assertEquals(new BigDecimal("38000.00"), accountService.getTotalSystemBalance());
        assertEquals(new BigDecimal("38000.00"), reportService.getTotalSystemBalance());
    }

    @Test
    void systemSettingsValidationPersistenceAndLimitEnforcementWork() {
        SessionManager.login(teller, null);
        assertThrows(AuthorizationException.class, () -> settingsService.updateSettings(SystemSettings.defaults()));

        SessionManager.login(admin, null);
        SystemSettings s = settingsService.getSettings();
        s.setMinDeposit(new BigDecimal("500.00"));
        s.setMaxDeposit(new BigDecimal("100.00")); // invalid min > max
        assertThrows(BusinessException.class, () -> settingsService.updateSettings(s));

        s.setMinDeposit(new BigDecimal("50.00"));
        s.setMaxDeposit(new BigDecimal("2000.00"));
        s.setMaxWithdrawal(new BigDecimal("1500.00"));
        s.setMaxTransfer(new BigDecimal("1000.00"));
        s.setPasswordMinLength(10);
        s.setPasswordRequireSpecial(true);
        settingsService.updateSettings(s);

        // Reloaded settings persist
        assertEquals(new BigDecimal("2000.00"), settingsService.reload().getMaxDeposit());

        // Password policy enforced
        assertThrows(BusinessException.class,
                () -> userService.createUser("staff_weak", "Weak1234", Role.TELLER, UserStatus.ACTIVE));
        assertDoesNotThrow(
                () -> userService.createUser("staff_strong", "Strong@1234", Role.TELLER, UserStatus.ACTIVE));

        // Transaction limits enforced for teller without bypassing balance/auth checks
        SessionManager.login(teller, null);
        assertThrows(BusinessException.class,
                () -> transactionService.deposit(acct1.getAccountNumber(), new BigDecimal("25.00"), "Below min"));
        assertThrows(BusinessException.class,
                () -> transactionService.deposit(acct1.getAccountNumber(), new BigDecimal("2500.00"), "Above max"));
        assertThrows(BusinessException.class,
                () -> transactionService.withdraw(acct1.getAccountNumber(), new BigDecimal("2000.00"), "Above max"));
        assertThrows(BusinessException.class,
                () -> transactionService.transfer(acct1.getAccountNumber(), acct2.getAccountNumber(), new BigDecimal("1200.00"), "Above max"));
    }

    @Test
    void loginHistoryRecordsSuccessFailureLockoutAndLogout() {
        SystemSettings s = SystemSettings.defaults();
        s.setMaxLoginAttempts(2);

        SessionManager.login(admin, null);
        settingsService.updateSettings(s);
        SessionManager.logout();

        assertThrows(BusinessException.class,
                () -> authService.login("teller1", "Wrong1"));
        assertThrows(BusinessException.class,
                () -> authService.login("teller1", "Wrong2"));

        // Third attempt is blocked even with the correct password.
        assertThrows(BusinessException.class,
                () -> authService.login("teller1", "Teller@1234"));

        // Admin logs in and views login history.
        authService.login("admin1", "Admin@1234");
        assertNotNull(SessionManager.getCurrentUser());

        List<LoginHistoryEntry> history =
                loginHistoryService.searchLoginHistory("teller1", null, null, null);

        assertEquals(3, history.size());
        assertEquals(LoginResult.BLOCKED, history.get(0).getLoginResult());
        assertEquals(LoginResult.FAILED, history.get(1).getLoginResult());

        // Test logout and session timeout recording, then re-authenticate as admin before protected search.
        authService.logout(true);
        assertNull(SessionManager.getCurrentUser());
        assertThrows(AuthorizationException.class,
                () -> loginHistoryService.searchLoginHistory("admin1", LoginResult.SUCCESS, null, null));

        authService.login("admin1", "Admin@1234");
        List<LoginHistoryEntry> adminHistory =
                loginHistoryService.searchLoginHistory(
                        "admin1", LoginResult.SUCCESS, null, null);

        assertTrue(adminHistory.stream()
                .anyMatch(e -> "SESSION_TIMEOUT".equals(e.getLogoutReason())));
    }

    @Test
    void notificationsIsolateUsersAndNeverFireOnRollback() {
        SessionManager.login(teller, null);

        // Force failure during transfer -> no notification should be created!
        store.setFailOnTransactionInsert(true);
        assertThrows(DaoException.class, () -> transactionService.transfer(
                acct1.getAccountNumber(), acct2.getAccountNumber(), new BigDecimal("500.00"), "Rollback test"));
        store.setFailOnTransactionInsert(false);

        authService.login("cust1", "Cust@1234");
        assertEquals(0, notificationService.getOwnUnreadCount());

        // Successful transfer notifies both sender (cust1) and receiver (cust2)
        SessionManager.login(teller, null);
        transactionService.transfer(acct1.getAccountNumber(), acct2.getAccountNumber(), new BigDecimal("500.00"), "Success");

        authService.login("cust1", "Cust@1234");
        List<Notification> c1Notifs = notificationService.getOwnNotifications(false);
        assertEquals(1, c1Notifs.size());
        assertEquals("TRANSFER_SENT", c1Notifs.get(0).getCategory());
        long c1NotifId = c1Notifs.get(0).getId();

        authService.login("cust2", "Cust@1234");
        List<Notification> c2Notifs = notificationService.getOwnNotifications(false);
        assertEquals(1, c2Notifs.size());
        assertEquals("TRANSFER_RECEIVED", c2Notifs.get(0).getCategory());

        // cust2 cannot mark cust1's notification as read
        assertThrows(AuthorizationException.class, () -> notificationService.markAsRead(c1NotifId));

        notificationService.markAllAsRead();
        assertEquals(0, notificationService.getOwnUnreadCount());
    }

    @Test
    void accountActivityReportCalculatesPerAccountVolume() {
        SessionManager.login(teller, null);
        transactionService.deposit(acct1.getAccountNumber(), new BigDecimal("500.00"), "Cash");

        SessionManager.login(manager, null);
        List<AccountActivityReportRow> rows = reportService.getAccountActivityReport(LocalDate.now(), LocalDate.now());
        AccountActivityReportRow abebeRow = rows.stream()
                .filter(r -> r.getAccountNumber().equals(acct1.getAccountNumber()))
                .findFirst().orElseThrow();
        assertEquals("Abebe Bikila", abebeRow.getCustomerName());
        assertEquals(2L, abebeRow.getTransactionCount()); // opening + 500 deposit
        assertEquals(new BigDecimal("20500.00"), abebeRow.getPeriodVolume());
    }

    @Test
    void secureIdSimulatedEnrollmentAuthAndSecurityRulesWorkForAllRoles() {
        // Unenrolled user rejected
        assertThrows(BusinessException.class,
                () -> secureIdService.authenticateWithSimulatedScan("admin1", true));

        // Enroll all 4 roles & verify duplicate enrollment rejected
        for (String[] creds : new String[][]{
                {"admin1", "Admin@1234"},
                {"manager1", "Manager@1234"},
                {"teller1", "Teller@1234"},
                {"cust1", "Cust@1234"}
        }) {
            authService.login(creds[0], creds[1]);
            String token = secureIdService.enrollCurrentUser("Lab Finger");
            assertTrue(token.startsWith("SIM-BIO-"));
            assertThrows(BusinessException.class, () -> secureIdService.enrollCurrentUser("Duplicate"));
            authService.logout();
        }

        // Failed simulated scan rejected
        assertThrows(BusinessException.class,
                () -> secureIdService.authenticateWithSimulatedScan("teller1", false));

        // Valid simulated scan authenticates with exact role
        User loggedTeller = secureIdService.authenticateWithSimulatedScan("teller1", true);
        assertEquals(Role.TELLER, loggedTeller.getRole());

        // Disable enrollment -> subsequent simulated scan fails, but normal password login still works!
        secureIdService.disableCurrentUserEnrollment();
        assertEquals(BiometricStatus.DISABLED, secureIdService.getCurrentUserEnrollment().orElseThrow().getStatus());
        authService.logout();

        assertThrows(BusinessException.class,
                () -> secureIdService.authenticateWithSimulatedScan("teller1", true));
        assertDoesNotThrow(() -> authService.login("teller1", "Teller@1234"));

        // Inactive user rejected even if enrolled
        User locked = seedUser("locked_bio", "Locked@1234", Role.TELLER, UserStatus.ACTIVE);
        authService.login("locked_bio", "Locked@1234");
        secureIdService.enrollCurrentUser("Locked Finger");
        authService.logout();
        SessionManager.login(admin, null);
        userService.updateUserRoleAndStatus(locked.getId(), Role.TELLER, UserStatus.INACTIVE);
        SessionManager.logout();

        assertThrows(BusinessException.class,
                () -> secureIdService.authenticateWithSimulatedScan("locked_bio", true));
    }

    @Test
    void backupValidationSafeguardsRejectInvalidAndTamperedFiles(@TempDir Path backupDir) throws Exception {
        BackupService backupService = new BackupService(
                () -> { throw new AssertionError("Should not connect on static validation"); },
                store.asBackupDao(),
                store.asAuditLogDao(),
                backupDir
        );

        Path missingFile = backupDir.resolve("missing.sql");
        SessionManager.login(teller, null);
        assertThrows(AuthorizationException.class, () -> backupService.validateBackup(missingFile));

        SessionManager.login(admin, null);
        assertThrows(BusinessException.class, () -> backupService.validateBackup(missingFile));

        Path badHeader = backupDir.resolve("bad_header.sql");
        Files.writeString(badHeader, "SELECT 1;", StandardCharsets.UTF_8);
        assertFalse(backupService.validateBackup(badHeader).isValid());

        String body = "INSERT INTO users (id) VALUES (1);\n";
        String checksum = BiometricVerifier.SimulatedBiometricVerifier.sha256Hex(body);
        Path validBackup = backupDir.resolve("valid_backup.sql");
        Files.writeString(validBackup,
                "-- BMS_BACKUP_V1\n"
                        + "-- CREATED_AT: 2026-12-18T12:00:00\n"
                        + "-- TABLE_COUNTS: users=1,customers=1,accounts=1,transactions=1\n"
                        + "-- SHA256: " + checksum + "\n"
                        + body,
                StandardCharsets.UTF_8);

        BackupValidationResult ok = backupService.validateBackup(validBackup);
        assertTrue(ok.isValid());
        assertEquals(1, ok.getTableRowCounts().get("users"));

        // Tamper with body -> checksum mismatch detected and restore blocked
        Files.writeString(validBackup,
                Files.readString(validBackup, StandardCharsets.UTF_8) + "INSERT INTO users (id) VALUES (99);\n",
                StandardCharsets.UTF_8);
        BackupValidationResult tampered = backupService.validateBackup(validBackup);
        assertFalse(tampered.isValid());
        assertThrows(BusinessException.class, () -> backupService.restoreBackup(validBackup));
    }
}
