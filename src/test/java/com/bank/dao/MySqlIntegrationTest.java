package com.bank.dao;

import com.bank.config.DatabaseConfig;
import com.bank.config.DatabaseConnection;
import com.bank.model.Account;
import com.bank.model.AccountStatus;
import com.bank.model.AccountType;
import com.bank.model.BackupRecord;
import com.bank.model.BackupStatus;
import com.bank.model.BackupType;
import com.bank.model.BackupValidationResult;
import com.bank.model.BankTransaction;
import com.bank.model.Customer;
import com.bank.model.LoginHistoryEntry;
import com.bank.model.LoginResult;
import com.bank.model.Role;
import com.bank.model.SystemSettings;
import com.bank.model.User;
import com.bank.model.UserStatus;
import com.bank.service.AccountService;
import com.bank.service.AuthService;
import com.bank.service.BackupService;
import com.bank.service.BiometricVerifier;
import com.bank.service.CustomerService;
import com.bank.service.NotificationService;
import com.bank.service.SecureIdService;
import com.bank.service.SystemSettingsService;
import com.bank.service.TransactionService;
import com.bank.util.PasswordUtil;
import com.bank.util.SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Real MySQL 8 integration tests running against the isolated banking_management_system_test database.
 * Automatically skipped if database.test.properties (or BMS_TEST_DB_* env vars) is not yet configured.
 */
class MySqlIntegrationTest {

    private DatabaseConfig testConfig;
    private ConnectionProvider provider;

    @BeforeEach
    void setUp() throws SQLException {
        SessionManager.logout();
        try {
            testConfig = DatabaseConfig.loadTest();
            Assumptions.assumeTrue(DatabaseConnection.testConnection(testConfig),
                    "Test database banking_management_system_test is not reachable.");
        } catch (IllegalStateException | SQLException ex) {
            Assumptions.abort("Skipping MySQL integration tests until banking_management_system_test is configured: "
                    + ex.getMessage());
        }

        provider = () -> DatabaseConnection.getConnection(testConfig);
    }

    @AfterEach
    void tearDown() {
        SessionManager.logout();
    }

    @Test
    void mysqlAtomicTransferAndReversalPersistCorrectly() {
        JdbcUserDao userDao = new JdbcUserDao(provider);
        JdbcCustomerDao customerDao = new JdbcCustomerDao(provider);
        JdbcAccountDao accountDao = new JdbcAccountDao(provider);
        JdbcTransactionDao txDao = new JdbcTransactionDao(provider);
        JdbcAuditLogDao auditDao = new JdbcAuditLogDao(provider);
        JdbcTransactionRunner txRunner = new JdbcTransactionRunner(provider);

        CustomerService customerService = new CustomerService(customerDao, userDao, auditDao, txRunner);
        AccountService accountService = new AccountService(accountDao, customerDao, txDao, auditDao, txRunner);
        TransactionService txService = new TransactionService(accountDao, txDao, auditDao, txRunner);

        String runId = String.valueOf(System.currentTimeMillis());

        User teller = new User();
        teller.setUsername("test_teller_" + runId);
        teller.setPasswordHash(PasswordUtil.hashPassword("Teller@1234"));
        teller.setRole(Role.TELLER);
        teller.setStatus(UserStatus.ACTIVE);
        teller = userDao.create(teller);

        SessionManager.login(teller, null);

        Customer c1 = customerService.createCustomer("Test One", "+1" + runId + "1", null, "Addis", null, null);
        Customer c2 = customerService.createCustomer("Test Two", "+1" + runId + "2", null, "Addis", null, null);

        Account a1 = accountService.openAccount(c1.getId(), AccountType.SAVINGS, new BigDecimal("2000.00"));
        Account a2 = accountService.openAccount(c2.getId(), AccountType.CURRENT, new BigDecimal("500.00"));

        BankTransaction dep = txService.deposit(
                a2.getAccountNumber(), new BigDecimal("100.00"), "Deposit owner metadata test");
        assertEquals("Test Two", dep.getDestinationAccountOwnerName());
        assertEquals(AccountType.CURRENT, dep.getDestinationAccountType());

        BankTransaction persistedDep = txDao.findById(dep.getId()).orElseThrow();
        assertEquals("Test Two", persistedDep.getDestinationAccountOwnerName());
        assertEquals(AccountType.CURRENT, persistedDep.getDestinationAccountType());

        BankTransaction trf = txService.transfer(
                a1.getAccountNumber(), a2.getAccountNumber(), new BigDecimal("750.00"), "JDBC integration test");

        BankTransaction persistedTrf = txDao.findById(trf.getId()).orElseThrow();
        assertEquals("Test One", persistedTrf.getSourceAccountOwnerName());
        assertEquals("Test Two", persistedTrf.getDestinationAccountOwnerName());
        assertEquals(AccountType.SAVINGS, persistedTrf.getSourceAccountType());
        assertEquals(AccountType.CURRENT, persistedTrf.getDestinationAccountType());

        assertEquals(new BigDecimal("1250.00"),
                accountDao.findById(a1.getId()).orElseThrow().getBalance());
        assertEquals(new BigDecimal("1350.00"),
                accountDao.findById(a2.getId()).orElseThrow().getBalance());

        txService.reverseTransaction(trf.getId(), "Integration reversal check");
        assertEquals(new BigDecimal("2000.00"),
                accountDao.findById(a1.getId()).orElseThrow().getBalance());
        assertEquals(new BigDecimal("600.00"),
                accountDao.findById(a2.getId()).orElseThrow().getBalance());
        assertEquals(AccountStatus.ACTIVE, accountDao.findById(a1.getId()).orElseThrow().getStatus());
    }

    @Test
    void mysqlEnhancementTablesPersistSettingsLoginHistoryNotificationsSecureIdAndBackup(@TempDir Path backupDir) {
        JdbcUserDao userDao = new JdbcUserDao(provider);
        JdbcCustomerDao customerDao = new JdbcCustomerDao(provider);
        JdbcAuditLogDao auditDao = new JdbcAuditLogDao(provider);
        JdbcTransactionRunner txRunner = new JdbcTransactionRunner(provider);
        JdbcSystemSettingsDao settingsDao = new JdbcSystemSettingsDao(provider);
        JdbcLoginHistoryDao loginHistoryDao = new JdbcLoginHistoryDao(provider);
        JdbcNotificationDao notificationDao = new JdbcNotificationDao(provider);
        JdbcBackupDao backupDao = new JdbcBackupDao(provider);
        JdbcBiometricEnrollmentDao bioDao = new JdbcBiometricEnrollmentDao(provider);

        SystemSettingsService settingsService = new SystemSettingsService(settingsDao, auditDao);
        AuthService authService = new AuthService(userDao, customerDao, auditDao, txRunner, loginHistoryDao, settingsService);
        NotificationService notificationService = new NotificationService(notificationDao, userDao, auditDao);
        SecureIdService secureIdService = new SecureIdService(userDao, customerDao, bioDao, loginHistoryDao,
                auditDao, settingsService, new BiometricVerifier.SimulatedBiometricVerifier());
        BackupService backupService = new BackupService(provider, backupDao, auditDao, backupDir);

        String runId = String.valueOf(System.currentTimeMillis());
        User admin = new User();
        admin.setUsername("test_admin_" + runId);
        admin.setPasswordHash(PasswordUtil.hashPassword("Admin@1234"));
        admin.setRole(Role.ADMIN);
        admin.setStatus(UserStatus.ACTIVE);
        admin = userDao.create(admin);

        SystemSettings loaded = settingsService.reload();
        assertEquals("ETB", loaded.getCurrencyDisplay());

        authService.login(admin.getUsername(), "Admin@1234");
        List<LoginHistoryEntry> history = loginHistoryDao.search(admin.getUsername(), LoginResult.SUCCESS, null, null);
        assertFalse(history.isEmpty());

        notificationService.notifyUser(admin.getId(), "Test Alert", "JDBC notification check", "INFO", "USER", admin.getId());
        assertEquals(1L, notificationService.getOwnUnreadCount());
        notificationService.markAllAsRead();
        assertEquals(0L, notificationService.getOwnUnreadCount());

        String simToken = secureIdService.enrollCurrentUser("Integration Finger");
        assertTrue(simToken.startsWith("SIM-BIO-"));
        authService.logout();

        User bioLoggedIn = secureIdService.authenticateWithSimulatedScan(admin.getUsername(), true);
        assertEquals(Role.ADMIN, bioLoggedIn.getRole());

        BackupRecord backup = backupService.createBackup(BackupType.MANUAL);
        assertEquals(BackupStatus.SUCCESS, backup.getStatus());
        Path backupFile = Path.of(backup.getFilePath());
        assertTrue(Files.exists(backupFile));
        BackupValidationResult validation = backupService.validateBackup(backupFile);
        assertTrue(validation.isValid());
    }
}
