package com.bank.service;

import com.bank.dao.AccountDao;
import com.bank.dao.AuditLogDao;
import com.bank.dao.CustomerDao;
import com.bank.dao.JdbcAccountDao;
import com.bank.dao.JdbcAuditLogDao;
import com.bank.dao.JdbcCustomerDao;
import com.bank.dao.JdbcNotificationDao;
import com.bank.dao.JdbcTransactionDao;
import com.bank.dao.JdbcTransactionRunner;
import com.bank.dao.JdbcUserDao;
import com.bank.dao.TransactionDao;
import com.bank.dao.TransactionRunner;
import com.bank.model.Account;
import com.bank.model.AccountStatus;
import com.bank.model.AccountType;
import com.bank.model.AuditLog;
import com.bank.model.BankTransaction;
import com.bank.model.Customer;
import com.bank.model.CustomerStatus;
import com.bank.model.Role;
import com.bank.model.TransactionStatus;
import com.bank.model.TransactionType;
import com.bank.model.User;
import com.bank.util.AuthorizationException;
import com.bank.util.BusinessException;
import com.bank.util.MoneyUtil;
import com.bank.util.ReferenceGenerator;
import com.bank.util.SessionManager;

import java.math.BigDecimal;
import java.util.List;

/**
 * Service for opening bank accounts, searching accounts, and enforcing account lifecycle rules.
 */
public class AccountService {

    private final AccountDao accountDao;
    private final CustomerDao customerDao;
    private final TransactionDao transactionDao;
    private final AuditLogDao auditLogDao;
    private final TransactionRunner transactionRunner;
    private final NotificationService notificationService;

    public AccountService() {
        this(new JdbcAccountDao(), new JdbcCustomerDao(), new JdbcTransactionDao(),
                new JdbcAuditLogDao(), new JdbcTransactionRunner(),
                new NotificationService(new JdbcNotificationDao(), new JdbcUserDao(), new JdbcAuditLogDao()));
    }

    public AccountService(AccountDao accountDao, CustomerDao customerDao, TransactionDao transactionDao,
                          AuditLogDao auditLogDao, TransactionRunner transactionRunner) {
        this(accountDao, customerDao, transactionDao, auditLogDao, transactionRunner, null);
    }

    public AccountService(AccountDao accountDao, CustomerDao customerDao, TransactionDao transactionDao,
                          AuditLogDao auditLogDao, TransactionRunner transactionRunner,
                          NotificationService notificationService) {
        this.accountDao = accountDao;
        this.customerDao = customerDao;
        this.transactionDao = transactionDao;
        this.auditLogDao = auditLogDao;
        this.transactionRunner = transactionRunner;
        this.notificationService = notificationService;
    }

    /**
     * Opens a new Savings or Current account for an active customer.
     * If an initial deposit (> 0) is provided, records a matching DEPOSIT transaction atomically.
     */
    public Account openAccount(long customerId, AccountType accountType, BigDecimal initialDeposit) {
        User actor = SessionManager.requireRole(Role.ADMIN, Role.TELLER);
        if (accountType == null) {
            throw new BusinessException("Account type is required.");
        }

        Customer customer = customerDao.findById(customerId)
                .orElseThrow(() -> new BusinessException("Selected customer does not exist."));
        if (customer.getStatus() != CustomerStatus.ACTIVE) {
            throw new BusinessException("Cannot open an account for an inactive customer.");
        }

        BigDecimal openingAmount = initialDeposit == null
                ? MoneyUtil.ZERO
                : MoneyUtil.requireNonNegative(initialDeposit);

        Account account = new Account();
        account.setCustomerId(customerId);
        account.setAccountNumber(generateUniqueAccountNumber(accountType));
        account.setAccountType(accountType);
        account.setBalance(MoneyUtil.ZERO);
        account.setStatus(AccountStatus.ACTIVE);
        account.setCustomerNumber(customer.getCustomerNumber());
        account.setCustomerName(customer.getFullName());

        return transactionRunner.runInTransaction(ctx -> {
            Account created = accountDao.create(account, ctx);
            if (openingAmount.compareTo(MoneyUtil.ZERO) > 0) {
                accountDao.updateBalance(created.getId(), openingAmount, ctx);
                created.setBalance(openingAmount);

                BankTransaction openingTx = new BankTransaction();
                openingTx.setReferenceNumber(ReferenceGenerator.generateTransactionReference(TransactionType.DEPOSIT));
                openingTx.setTransactionType(TransactionType.DEPOSIT);
                openingTx.setDestinationAccountId(created.getId());
                openingTx.setAmount(openingAmount);
                openingTx.setStatus(TransactionStatus.SUCCESSFUL);
                openingTx.setDescription("Opening deposit for " + created.getAccountNumber());
                openingTx.setPerformedBy(actor.getId());
                transactionDao.create(openingTx, ctx);
            }

            auditLogDao.create(new AuditLog(actor.getId(), "ACCOUNT_OPENED", "ACCOUNT", created.getId(),
                    "Opened " + accountType + " account " + created.getAccountNumber()
                            + " for customer " + customer.getCustomerNumber()
                            + " with initial balance " + MoneyUtil.formatEtb(openingAmount)), ctx);
            return created;
        });
    }

    /**
     * Searches all accounts (staff roles only).
     */
    public List<Account> searchAccounts(String keyword, AccountStatus status) {
        SessionManager.requireRole(Role.ADMIN, Role.TELLER, Role.MANAGER);
        return accountDao.search(keyword, status);
    }

    /**
     * Returns accounts belonging to a specific customer (enforces customer isolation).
     */
    public List<Account> getCustomerAccounts(long customerId) {
        User actor = SessionManager.requireAuthenticatedUser();
        if (actor.getRole() == Role.CUSTOMER) {
            Long ownId = SessionManager.getCurrentCustomerId();
            if (ownId == null || ownId != customerId) {
                throw new AuthorizationException("Customers may only view their own bank accounts.");
            }
        }
        return accountDao.findByCustomerId(customerId);
    }

    /**
     * Returns all accounts for the logged-in customer.
     */
    public List<Account> getOwnAccounts() {
        SessionManager.requireRole(Role.CUSTOMER);
        Long ownId = SessionManager.getCurrentCustomerId();
        if (ownId == null) {
            throw new AuthorizationException("No customer profile linked to current session.");
        }
        return accountDao.findByCustomerId(ownId);
    }

    /**
     * Looks up a single account by account number, enforcing customer ownership if caller is a CUSTOMER.
     */
    public Account findByAccountNumber(String accountNumber) {
        User actor = SessionManager.requireAuthenticatedUser();
        if (accountNumber == null || accountNumber.trim().isEmpty()) {
            throw new BusinessException("Account number is required.");
        }
        Account account = accountDao.findByAccountNumber(accountNumber.trim())
                .orElseThrow(() -> new BusinessException("Account '" + accountNumber.trim() + "' not found."));

        if (actor.getRole() == Role.CUSTOMER) {
            Long ownId = SessionManager.getCurrentCustomerId();
            if (ownId == null || account.getCustomerId() != ownId) {
                throw new AuthorizationException("Access denied: account belongs to another customer.");
            }
        }
        return account;
    }

    /**
     * Changes an account's status (ACTIVE, INACTIVE, SUSPENDED, CLOSED).
     * Restricted to ADMIN. Closing requires zero balance.
     */
    public void updateAccountStatus(long accountId, AccountStatus newStatus) {
        User actor = SessionManager.requireRole(Role.ADMIN);
        if (newStatus == null) {
            throw new BusinessException("Target account status is required.");
        }

        Account account = accountDao.findById(accountId)
                .orElseThrow(() -> new BusinessException("Account not found."));

        if (account.getStatus() == AccountStatus.CLOSED && newStatus != AccountStatus.CLOSED) {
            throw new BusinessException("Closed accounts cannot be reopened.");
        }
        if (newStatus == AccountStatus.CLOSED && account.getBalance().compareTo(MoneyUtil.ZERO) != 0) {
            throw new BusinessException("Cannot close an account with a non-zero balance ("
                    + MoneyUtil.formatEtb(account.getBalance()) + "). Withdraw or transfer funds first.");
        }

        accountDao.updateStatus(accountId, newStatus);
        auditLogDao.create(new AuditLog(actor.getId(), "ACCOUNT_STATUS_CHANGED", "ACCOUNT", accountId,
                "Changed account " + account.getAccountNumber() + " status from "
                        + account.getStatus() + " to " + newStatus));

        if (notificationService != null) {
            customerDao.findById(account.getCustomerId())
                    .filter(c -> c.getUserId() != null)
                    .ifPresent(c -> notificationService.notifyUser(
                            c.getUserId(),
                            "Account Status Updated",
                            "Your account " + MoneyUtil.maskAccountNumber(account.getAccountNumber())
                                    + " status changed from " + account.getStatus() + " to " + newStatus + ".",
                            "ACCOUNT_STATUS",
                            "ACCOUNT",
                            account.getId()));
        }
    }

    public long countAllAccounts() {
        SessionManager.requireRole(Role.ADMIN, Role.MANAGER, Role.TELLER);
        return accountDao.countAll();
    }

    public long countAccountsByStatus(AccountStatus status) {
        SessionManager.requireRole(Role.ADMIN, Role.MANAGER, Role.TELLER);
        return accountDao.countByStatus(status);
    }

    public BigDecimal getTotalSystemBalance() {
        SessionManager.requireRole(Role.ADMIN, Role.MANAGER);
        return accountDao.sumActiveBalances();
    }

    private String generateUniqueAccountNumber(AccountType type) {
        for (int i = 0; i < 10; i++) {
            String candidate = ReferenceGenerator.generateAccountNumber(type);
            if (accountDao.findByAccountNumber(candidate).isEmpty()) {
                return candidate;
            }
        }
        throw new BusinessException("Could not generate a unique account number.");
    }
}
