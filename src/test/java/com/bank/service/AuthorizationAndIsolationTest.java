package com.bank.service;

import com.bank.model.Account;
import com.bank.model.AccountStatus;
import com.bank.model.AccountType;
import com.bank.model.Customer;
import com.bank.model.Role;
import com.bank.model.User;
import com.bank.model.UserStatus;
import com.bank.util.AuthorizationException;
import com.bank.util.BusinessException;
import com.bank.util.PasswordUtil;
import com.bank.util.SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AuthorizationAndIsolationTest {

    private InMemoryBankingStore store;
    private AuthService authService;
    private UserService userService;
    private CustomerService customerService;
    private AccountService accountService;
    private TransactionService transactionService;
    private ReportService reportService;

    private Customer customerA;
    private Customer customerB;
    private Account accountA;
    private Account accountB;

    @BeforeEach
    void setUp() {
        SessionManager.logout();
        store = new InMemoryBankingStore();
        authService = new AuthService(store.asUserDao(), store.asCustomerDao(), store.asAuditLogDao(), store);
        userService = new UserService(store.asUserDao(), store.asAuditLogDao());
        customerService = new CustomerService(store.asCustomerDao(), store.asUserDao(), store.asAuditLogDao(), store);
        accountService = new AccountService(store.asAccountDao(), store.asCustomerDao(),
                store.asTransactionDao(), store.asAuditLogDao(), store);
        transactionService = new TransactionService(
                store.asAccountDao(), store.asTransactionDao(), store.asAuditLogDao(), store);
        reportService = new ReportService(store.asTransactionDao(), store.asCustomerDao(), store.asAccountDao());

        User admin = createUser("admin1", Role.ADMIN);
        createUser("teller1", Role.TELLER);
        createUser("manager1", Role.MANAGER);

        SessionManager.login(admin, null);
        customerA = customerService.createCustomer(
                "Abebe Bikila", "+251911000101", "a@demo.et", "Bole", "custA", "Cust@1234");
        customerB = customerService.createCustomer(
                "Tigist Lemma", "+251911000102", "b@demo.et", "Yeka", "custB", "Cust@1234");

        accountA = accountService.openAccount(customerA.getId(), AccountType.SAVINGS, new BigDecimal("5000.00"));
        accountB = accountService.openAccount(customerB.getId(), AccountType.SAVINGS, new BigDecimal("3000.00"));
        SessionManager.logout();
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
    void t04CustomerCannotAccessAnotherCustomersProfileAccountsOrTransactions() {
        authService.login("custA", "Cust@1234");

        assertEquals(1, accountService.getOwnAccounts().size());
        assertThrows(AuthorizationException.class, () -> customerService.getCustomerById(customerB.getId()));
        assertThrows(AuthorizationException.class, () -> accountService.getCustomerAccounts(customerB.getId()));
        assertThrows(AuthorizationException.class, () -> accountService.findByAccountNumber(accountB.getAccountNumber()));
        assertThrows(AuthorizationException.class, () -> transactionService.getTransactionsForAccount(accountB.getId()));
        assertThrows(AuthorizationException.class, () -> customerService.searchCustomers(""));

        List<?> ownTx = transactionService.searchTransactions(null, null, null, null, null);
        assertEquals(1, ownTx.size());
    }

    @Test
    void managerIsStrictlyReadOnlyForOperations() {
        authService.login("manager1", "Pass@1234");

        assertDoesNotThrow(() -> reportService.getDailyReport(null));
        assertThrows(AuthorizationException.class,
                () -> transactionService.deposit(accountA.getAccountNumber(), new BigDecimal("100.00"), "Test"));
        assertThrows(AuthorizationException.class,
                () -> transactionService.withdraw(accountA.getAccountNumber(), new BigDecimal("100.00"), "Test"));
        assertThrows(AuthorizationException.class,
                () -> transactionService.transfer(accountA.getAccountNumber(), accountB.getAccountNumber(), new BigDecimal("100.00"), "Test"));
        assertThrows(AuthorizationException.class,
                () -> userService.createUser("hacker", "Pass@1234", Role.ADMIN, UserStatus.ACTIVE));
        assertThrows(AuthorizationException.class,
                () -> accountService.updateAccountStatus(accountA.getId(), AccountStatus.SUSPENDED));
    }

    @Test
    void tellerCannotManageUsersOrChangeAccountStatusAndAdminCannotExecuteCounterTransactions() {
        authService.login("teller1", "Pass@1234");
        assertThrows(AuthorizationException.class,
                () -> userService.createUser("newstaff", "Pass@1234", Role.TELLER, UserStatus.ACTIVE));
        assertThrows(AuthorizationException.class,
                () -> accountService.updateAccountStatus(accountA.getId(), AccountStatus.SUSPENDED));

        authService.login("admin1", "Pass@1234");
        assertThrows(AuthorizationException.class,
                () -> transactionService.deposit(accountA.getAccountNumber(), new BigDecimal("100.00"), "Bypass"));
        assertThrows(AuthorizationException.class,
                () -> transactionService.transfer(accountA.getAccountNumber(), accountB.getAccountNumber(), new BigDecimal("100.00"), "Bypass"));

        User currentAdmin = SessionManager.getCurrentUser();
        assertThrows(BusinessException.class,
                () -> userService.updateUserRoleAndStatus(currentAdmin.getId(), Role.ADMIN, UserStatus.INACTIVE));
    }
}
