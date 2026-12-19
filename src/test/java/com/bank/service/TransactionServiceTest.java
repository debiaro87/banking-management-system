package com.bank.service;

import com.bank.controller.UiUtil;
import com.bank.dao.DaoException;
import com.bank.model.Account;
import com.bank.model.AccountStatus;
import com.bank.model.AccountType;
import com.bank.model.BankTransaction;
import com.bank.model.Customer;
import com.bank.model.Role;
import com.bank.model.TransactionReportSummary;
import com.bank.model.TransactionStatus;
import com.bank.model.User;
import com.bank.model.UserStatus;
import com.bank.util.BusinessException;
import com.bank.util.PasswordUtil;
import com.bank.util.SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class TransactionServiceTest {

    private InMemoryBankingStore store;
    private AccountService accountService;
    private TransactionService transactionService;
    private ReportService reportService;

    private User admin;
    private User teller;
    private User manager;
    private Account accountA;
    private Account accountB;

    @BeforeEach
    void setUp() {
        SessionManager.logout();
        store = new InMemoryBankingStore();
        CustomerService customerService = new CustomerService(
                store.asCustomerDao(), store.asUserDao(), store.asAuditLogDao(), store);
        accountService = new AccountService(store.asAccountDao(), store.asCustomerDao(),
                store.asTransactionDao(), store.asAuditLogDao(), store);
        transactionService = new TransactionService(
                store.asAccountDao(), store.asTransactionDao(), store.asAuditLogDao(), store);
        reportService = new ReportService(store.asTransactionDao(), store.asCustomerDao(), store.asAccountDao());

        admin = createUser("admin1", Role.ADMIN);
        teller = createUser("teller1", Role.TELLER);
        manager = createUser("manager1", Role.MANAGER);

        SessionManager.login(teller, null);
        Customer c1 = customerService.createCustomer("Customer One", "+251911000001", null, "Addis", null, null);
        Customer c2 = customerService.createCustomer("Customer Two", "+251911000002", null, "Adama", null, null);
        accountA = accountService.openAccount(c1.getId(), AccountType.SAVINGS, new BigDecimal("1000.00"));
        accountB = accountService.openAccount(c2.getId(), AccountType.CURRENT, new BigDecimal("500.00"));
    }

    private User createUser(String username, Role role) {
        User u = new User();
        u.setUsername(username);
        u.setPasswordHash(PasswordUtil.hashPassword("Pass@1234"));
        u.setRole(role);
        u.setStatus(UserStatus.ACTIVE);
        return store.asUserDao().create(u);
    }

    @AfterEach
    void tearDown() {
        SessionManager.logout();
    }

    @Test
    void t05AndT06DepositValidAndInvalidAmounts() {
        BankTransaction dep = transactionService.deposit(accountA.getAccountNumber(), new BigDecimal("250.50"), "Cash");
        assertEquals(TransactionStatus.SUCCESSFUL, dep.getStatus());
        assertEquals("Customer One", dep.getDestinationAccountOwnerName());
        assertEquals(AccountType.SAVINGS, dep.getDestinationAccountType());
        assertEquals(new BigDecimal("1250.50"),
                accountService.findByAccountNumber(accountA.getAccountNumber()).getBalance());

        String depositReceipt = UiUtil.formatDepositReceipt(dep);
        assertTrue(depositReceipt.contains("Type      : DEPOSIT"));
        assertTrue(depositReceipt.contains("Owner     : Customer One"));
        assertTrue(depositReceipt.contains(accountA.getAccountNumber()));
        assertTrue(depositReceipt.contains("Acct Type : SAVINGS"));
        assertTrue(depositReceipt.contains("Amount    : ETB 250.50"));
        assertTrue(depositReceipt.contains("Reference : " + dep.getReferenceNumber()));
        assertTrue(depositReceipt.contains("Date/Time : "));
        assertTrue(depositReceipt.contains("Status    : SUCCESSFUL"));

        assertThrows(BusinessException.class,
                () -> transactionService.deposit(accountA.getAccountNumber(), BigDecimal.ZERO, "Zero"));
        assertThrows(BusinessException.class,
                () -> transactionService.deposit(accountA.getAccountNumber(), new BigDecimal("-50.00"), "Negative"));
    }

    @Test
    void depositRejectsZeroAndNegativeAmountsWithoutDatabaseOrBalanceChanges() {
        BigDecimal initialBalance = accountService.findByAccountNumber(accountA.getAccountNumber()).getBalance();
        int txCountBefore = transactionService.getTransactionsForAccount(accountA.getId()).size();
        int auditCountBefore = store.asAuditLogDao().search(null, null, null, null).size();

        for (String rawInvalid : new String[]{"0", "0.00", "-0.01", "-100.00"}) {
            BigDecimal invalidAmount = new BigDecimal(rawInvalid);
            BusinessException ex = assertThrows(BusinessException.class,
                    () -> transactionService.deposit(accountA.getAccountNumber(), invalidAmount, "Invalid deposit"));
            assertEquals("Amount must be greater than zero.", ex.getMessage());
        }

        assertEquals(initialBalance, accountService.findByAccountNumber(accountA.getAccountNumber()).getBalance());
        assertEquals(txCountBefore, transactionService.getTransactionsForAccount(accountA.getId()).size());
        assertEquals(auditCountBefore, store.asAuditLogDao().search(null, null, null, null).size());
    }

    @Test
    void t07WithdrawRejectsInsufficientFundsWithoutChangingBalance() {
        assertThrows(BusinessException.class,
                () -> transactionService.withdraw(accountA.getAccountNumber(), new BigDecimal("1500.00"), "Overdraw"));
        assertEquals(new BigDecimal("1000.00"),
                accountService.findByAccountNumber(accountA.getAccountNumber()).getBalance());

        BankTransaction wdr = transactionService.withdraw(
                accountA.getAccountNumber(), new BigDecimal("150.00"), "Counter cash");
        assertEquals("Customer One", wdr.getSourceAccountOwnerName());
        assertEquals(AccountType.SAVINGS, wdr.getSourceAccountType());
        String wdrReceipt = UiUtil.formatTransactionReceipt(wdr);
        assertTrue(wdrReceipt.contains("Type      : WITHDRAWAL"));
        assertTrue(wdrReceipt.contains("Owner     : Customer One"));
        assertTrue(wdrReceipt.contains(accountA.getAccountNumber()));
        assertTrue(wdrReceipt.contains("Acct Type : SAVINGS"));
        assertTrue(wdrReceipt.contains("Amount    : ETB 150.00"));
        assertTrue(wdrReceipt.contains("Reference : " + wdr.getReferenceNumber()));
        assertTrue(wdrReceipt.contains("Status    : SUCCESSFUL"));
        assertTrue(wdrReceipt.contains("Details   : Counter cash"));
    }

    @Test
    void t08AndT10AtomicTransferPreservesTotalBalanceAndRejectsSameAccount() {
        BigDecimal totalBefore = accountA.getBalance().add(accountB.getBalance());

        BankTransaction trf = transactionService.transfer(
                accountA.getAccountNumber(), accountB.getAccountNumber(), new BigDecimal("350.00"), "Rent");
        assertEquals(TransactionStatus.SUCCESSFUL, trf.getStatus());
        assertEquals("Customer One", trf.getSourceAccountOwnerName());
        assertEquals("Customer Two", trf.getDestinationAccountOwnerName());
        String trfReceipt = UiUtil.formatTransactionReceipt(trf);
        assertTrue(trfReceipt.contains("Type      : TRANSFER"));
        assertTrue(trfReceipt.contains("From Owner: Customer One"));
        assertTrue(trfReceipt.contains("To Owner  : Customer Two"));
        assertTrue(trfReceipt.contains(accountA.getAccountNumber()));
        assertTrue(trfReceipt.contains(accountB.getAccountNumber()));
        assertTrue(trfReceipt.contains("From Type : SAVINGS"));
        assertTrue(trfReceipt.contains("To Type   : CURRENT"));
        assertTrue(trfReceipt.contains("Amount    : ETB 350.00"));
        assertTrue(trfReceipt.contains("Details   : Rent"));

        Account updatedA = accountService.findByAccountNumber(accountA.getAccountNumber());
        Account updatedB = accountService.findByAccountNumber(accountB.getAccountNumber());
        assertEquals(new BigDecimal("650.00"), updatedA.getBalance());
        assertEquals(new BigDecimal("850.00"), updatedB.getBalance());
        assertEquals(totalBefore, updatedA.getBalance().add(updatedB.getBalance()));

        assertThrows(BusinessException.class, () -> transactionService.transfer(
                accountA.getAccountNumber(), accountA.getAccountNumber(), new BigDecimal("10.00"), "Self"));
    }

    @Test
    void t09ForcedFailureDuringTransferRollsBackBothAccounts() {
        store.setFailOnTransactionInsert(true);
        assertThrows(DaoException.class, () -> transactionService.transfer(
                accountA.getAccountNumber(), accountB.getAccountNumber(), new BigDecimal("200.00"), "Fail mid-way"));
        store.setFailOnTransactionInsert(false);

        assertEquals(new BigDecimal("1000.00"),
                accountService.findByAccountNumber(accountA.getAccountNumber()).getBalance());
        assertEquals(new BigDecimal("500.00"),
                accountService.findByAccountNumber(accountB.getAccountNumber()).getBalance());
    }

    @Test
    void t11SuspendedAccountRejectsTransactionsAndClosingRequiresZeroBalance() {
        SessionManager.login(admin, null);
        assertThrows(BusinessException.class,
                () -> accountService.updateAccountStatus(accountA.getId(), AccountStatus.CLOSED));
        accountService.updateAccountStatus(accountA.getId(), AccountStatus.SUSPENDED);

        SessionManager.login(teller, null);
        assertThrows(BusinessException.class,
                () -> transactionService.deposit(accountA.getAccountNumber(), new BigDecimal("100.00"), "Suspended"));
        assertThrows(BusinessException.class,
                () -> transactionService.withdraw(accountA.getAccountNumber(), new BigDecimal("100.00"), "Suspended"));
    }

    @Test
    void t13AndT14ReversalWorksOnceAndReportsReconcileWithoutDoubleCounting() {
        BankTransaction trf = transactionService.transfer(
                accountA.getAccountNumber(), accountB.getAccountNumber(), new BigDecimal("400.00"), "Erroneous");
        assertEquals(new BigDecimal("600.00"),
                accountService.findByAccountNumber(accountA.getAccountNumber()).getBalance());
        assertEquals(new BigDecimal("900.00"),
                accountService.findByAccountNumber(accountB.getAccountNumber()).getBalance());

        BankTransaction comp = transactionService.reverseTransaction(trf.getId(), "Wrong beneficiary");
        assertEquals(trf.getId(), comp.getReversalOfTransactionId());
        assertEquals(new BigDecimal("1000.00"),
                accountService.findByAccountNumber(accountA.getAccountNumber()).getBalance());
        assertEquals(new BigDecimal("500.00"),
                accountService.findByAccountNumber(accountB.getAccountNumber()).getBalance());

        // Duplicate reversal must fail
        assertThrows(BusinessException.class,
                () -> transactionService.reverseTransaction(trf.getId(), "Second attempt"));
        // Reversing the compensating transaction itself must fail
        assertThrows(BusinessException.class,
                () -> transactionService.reverseTransaction(comp.getId(), "Reverse reversal"));

        SessionManager.login(manager, null);
        TransactionReportSummary summary = reportService.getDailyReport(LocalDate.now());
        // Opening deposits: 1000 + 500 = 1500. Reversed transfer (400) is excluded from active transferTotal
        // and tracked in reversedTotal; compensating entry does not inflate transferTotal.
        assertEquals(new BigDecimal("1500.00"), summary.getDepositTotal());
        assertEquals(new BigDecimal("0.00"), summary.getTransferTotal());
        assertEquals(new BigDecimal("400.00"), summary.getReversedTotal());
        assertEquals(1L, summary.getReversedCount());
    }
}
