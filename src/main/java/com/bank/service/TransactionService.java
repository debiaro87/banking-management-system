package com.bank.service;

import com.bank.dao.AccountDao;
import com.bank.dao.AuditLogDao;
import com.bank.dao.CustomerDao;
import com.bank.dao.JdbcAccountDao;
import com.bank.dao.JdbcAuditLogDao;
import com.bank.dao.JdbcCustomerDao;
import com.bank.dao.JdbcNotificationDao;
import com.bank.dao.JdbcSystemSettingsDao;
import com.bank.dao.JdbcTransactionDao;
import com.bank.dao.JdbcTransactionRunner;
import com.bank.dao.JdbcUserDao;
import com.bank.dao.TransactionContext;
import com.bank.dao.TransactionDao;
import com.bank.dao.TransactionRunner;
import com.bank.model.Account;
import com.bank.model.AccountStatus;
import com.bank.model.AuditLog;
import com.bank.model.BankTransaction;
import com.bank.model.Role;
import com.bank.model.SystemSettings;
import com.bank.model.TransactionStatus;
import com.bank.model.TransactionType;
import com.bank.model.User;
import com.bank.util.AuthorizationException;
import com.bank.util.BusinessException;
import com.bank.util.MoneyUtil;
import com.bank.util.ReferenceGenerator;
import com.bank.util.SessionManager;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Core financial transaction service handling deposits, withdrawals, atomic transfers,
 * transaction history queries, and controlled transaction reversals.
 */
public class TransactionService {

    private final AccountDao accountDao;
    private final TransactionDao transactionDao;
    private final AuditLogDao auditLogDao;
    private final TransactionRunner transactionRunner;
    private final SystemSettingsService settingsService;
    private final NotificationService notificationService;
    private final CustomerDao customerDao;

    public TransactionService() {
        this(new JdbcAccountDao(), new JdbcTransactionDao(), new JdbcAuditLogDao(), new JdbcTransactionRunner(),
                new SystemSettingsService(new JdbcSystemSettingsDao(), new JdbcAuditLogDao()),
                new NotificationService(new JdbcNotificationDao(), new JdbcUserDao(), new JdbcAuditLogDao()),
                new JdbcCustomerDao());
    }

    public TransactionService(AccountDao accountDao, TransactionDao transactionDao,
                              AuditLogDao auditLogDao, TransactionRunner transactionRunner) {
        this(accountDao, transactionDao, auditLogDao, transactionRunner, null, null, null);
    }

    public TransactionService(AccountDao accountDao, TransactionDao transactionDao,
                              AuditLogDao auditLogDao, TransactionRunner transactionRunner,
                              SystemSettingsService settingsService,
                              NotificationService notificationService,
                              CustomerDao customerDao) {
        this.accountDao = accountDao;
        this.transactionDao = transactionDao;
        this.auditLogDao = auditLogDao;
        this.transactionRunner = transactionRunner;
        this.settingsService = settingsService;
        this.notificationService = notificationService;
        this.customerDao = customerDao;
    }

    /**
     * Deposits a positive ETB amount into an ACTIVE account (Bank Teller only).
     */
    public BankTransaction deposit(String accountNumber, BigDecimal rawAmount, String description) {
        User actor = SessionManager.requireRole(Role.TELLER);
        BigDecimal amount = MoneyUtil.requirePositive(rawAmount);
        if (settingsService != null) {
            SystemSettings settings = settingsService.getSettings();
            SystemSettingsService.validateAmountWithinLimit(
                    amount, settings.getMinDeposit(), settings.getMaxDeposit(), "Deposit");
        }
        String cleanAccountNum = requireAccountNumber(accountNumber, "Destination account number");

        Account lookup = accountDao.findByAccountNumber(cleanAccountNum)
                .orElseThrow(() -> new BusinessException("Account '" + cleanAccountNum + "' was not found."));

        BankTransaction saved = transactionRunner.runInTransaction(ctx -> {
            Account account = lockActiveAccount(lookup.getId(), ctx);
            BigDecimal updatedBalance = MoneyUtil.normalize(account.getBalance().add(amount));
            accountDao.updateBalance(account.getId(), updatedBalance, ctx);

            BankTransaction tx = new BankTransaction();
            tx.setReferenceNumber(generateUniqueReference(TransactionType.DEPOSIT));
            tx.setTransactionType(TransactionType.DEPOSIT);
            tx.setDestinationAccountId(account.getId());
            tx.setDestinationAccountNumber(account.getAccountNumber());
            tx.setDestinationAccountOwnerName(account.getCustomerName());
            tx.setDestinationAccountType(account.getAccountType());
            tx.setAmount(amount);
            tx.setStatus(TransactionStatus.SUCCESSFUL);
            tx.setDescription(cleanDescription(description, "Cash deposit"));
            tx.setPerformedBy(actor.getId());
            tx.setPerformedByUsername(actor.getUsername());
            tx.setCreatedAt(LocalDateTime.now());

            BankTransaction created = transactionDao.create(tx, ctx);
            auditLogDao.create(new AuditLog(actor.getId(), "DEPOSIT_COMPLETED", "TRANSACTION", created.getId(),
                    "Deposited " + MoneyUtil.formatEtb(amount) + " into "
                            + MoneyUtil.maskAccountNumber(account.getAccountNumber())
                            + " (Ref: " + created.getReferenceNumber() + ")"), ctx);
            return created;
        });

        notifyCustomerAccount(lookup.getCustomerId(), "Deposit Completed",
                "Credited " + MoneyUtil.formatEtb(amount) + " to account "
                        + MoneyUtil.maskAccountNumber(lookup.getAccountNumber())
                        + " (Ref: " + saved.getReferenceNumber() + ").",
                "DEPOSIT", saved.getId());
        return saved;
    }

    /**
     * Withdraws a positive ETB amount from an ACTIVE account when funds are sufficient (Bank Teller only).
     */
    public BankTransaction withdraw(String accountNumber, BigDecimal rawAmount, String description) {
        User actor = SessionManager.requireRole(Role.TELLER);
        BigDecimal amount = MoneyUtil.requirePositive(rawAmount);
        if (settingsService != null) {
            SystemSettings settings = settingsService.getSettings();
            SystemSettingsService.validateAmountWithinLimit(
                    amount, settings.getMinWithdrawal(), settings.getMaxWithdrawal(), "Withdrawal");
        }
        String cleanAccountNum = requireAccountNumber(accountNumber, "Source account number");

        Account lookup = accountDao.findByAccountNumber(cleanAccountNum)
                .orElseThrow(() -> new BusinessException("Account '" + cleanAccountNum + "' was not found."));

        BankTransaction saved = transactionRunner.runInTransaction(ctx -> {
            Account account = lockActiveAccount(lookup.getId(), ctx);
            if (account.getBalance().compareTo(amount) < 0) {
                throw new BusinessException("Insufficient funds. Available balance: "
                        + MoneyUtil.formatEtb(account.getBalance()));
            }

            BigDecimal updatedBalance = MoneyUtil.normalize(account.getBalance().subtract(amount));
            accountDao.updateBalance(account.getId(), updatedBalance, ctx);

            BankTransaction tx = new BankTransaction();
            tx.setReferenceNumber(generateUniqueReference(TransactionType.WITHDRAWAL));
            tx.setTransactionType(TransactionType.WITHDRAWAL);
            tx.setSourceAccountId(account.getId());
            tx.setSourceAccountNumber(account.getAccountNumber());
            tx.setSourceAccountOwnerName(account.getCustomerName());
            tx.setSourceAccountType(account.getAccountType());
            tx.setAmount(amount);
            tx.setStatus(TransactionStatus.SUCCESSFUL);
            tx.setDescription(cleanDescription(description, "Cash withdrawal"));
            tx.setPerformedBy(actor.getId());
            tx.setPerformedByUsername(actor.getUsername());
            tx.setCreatedAt(LocalDateTime.now());

            BankTransaction created = transactionDao.create(tx, ctx);
            auditLogDao.create(new AuditLog(actor.getId(), "WITHDRAWAL_COMPLETED", "TRANSACTION", created.getId(),
                    "Withdrew " + MoneyUtil.formatEtb(amount) + " from "
                            + MoneyUtil.maskAccountNumber(account.getAccountNumber())
                            + " (Ref: " + created.getReferenceNumber() + ")"), ctx);
            return created;
        });

        notifyCustomerAccount(lookup.getCustomerId(), "Withdrawal Completed",
                "Debited " + MoneyUtil.formatEtb(amount) + " from account "
                        + MoneyUtil.maskAccountNumber(lookup.getAccountNumber())
                        + " (Ref: " + saved.getReferenceNumber() + ").",
                "WITHDRAWAL", saved.getId());
        return saved;
    }

    /**
     * Atomically transfers ETB from source account to destination account (Bank Teller only).
     * Both account updates and transaction persistence commit together or roll back together.
     */
    public BankTransaction transfer(String sourceAccountNumber, String destinationAccountNumber,
                                    BigDecimal rawAmount, String description) {
        User actor = SessionManager.requireRole(Role.TELLER);
        BigDecimal amount = MoneyUtil.requirePositive(rawAmount);
        if (settingsService != null) {
            SystemSettings settings = settingsService.getSettings();
            SystemSettingsService.validateAmountWithinLimit(
                    amount, settings.getMinTransfer(), settings.getMaxTransfer(), "Transfer");
        }
        String cleanSource = requireAccountNumber(sourceAccountNumber, "Source account number");
        String cleanDest = requireAccountNumber(destinationAccountNumber, "Destination account number");

        if (cleanSource.equals(cleanDest)) {
            throw new BusinessException("Source and destination accounts must be different.");
        }

        Account sourceLookup = accountDao.findByAccountNumber(cleanSource)
                .orElseThrow(() -> new BusinessException("Source account '" + cleanSource + "' was not found."));
        Account destLookup = accountDao.findByAccountNumber(cleanDest)
                .orElseThrow(() -> new BusinessException("Destination account '" + cleanDest + "' was not found."));

        BankTransaction saved = transactionRunner.runInTransaction(ctx -> {
            // Lock both rows in deterministic ascending ID order to prevent deadlocks
            long firstId = Math.min(sourceLookup.getId(), destLookup.getId());
            long secondId = Math.max(sourceLookup.getId(), destLookup.getId());

            Account firstLocked = lockActiveAccount(firstId, ctx);
            Account secondLocked = lockActiveAccount(secondId, ctx);

            Account source = sourceLookup.getId() == firstLocked.getId() ? firstLocked : secondLocked;
            Account destination = destLookup.getId() == firstLocked.getId() ? firstLocked : secondLocked;

            if (source.getBalance().compareTo(amount) < 0) {
                throw new BusinessException("Insufficient funds in source account. Available balance: "
                        + MoneyUtil.formatEtb(source.getBalance()));
            }

            BigDecimal newSourceBalance = MoneyUtil.normalize(source.getBalance().subtract(amount));
            BigDecimal newDestBalance = MoneyUtil.normalize(destination.getBalance().add(amount));

            accountDao.updateBalance(source.getId(), newSourceBalance, ctx);
            accountDao.updateBalance(destination.getId(), newDestBalance, ctx);

            BankTransaction tx = new BankTransaction();
            tx.setReferenceNumber(generateUniqueReference(TransactionType.TRANSFER));
            tx.setTransactionType(TransactionType.TRANSFER);
            tx.setSourceAccountId(source.getId());
            tx.setDestinationAccountId(destination.getId());
            tx.setSourceAccountNumber(source.getAccountNumber());
            tx.setSourceAccountOwnerName(source.getCustomerName());
            tx.setSourceAccountType(source.getAccountType());
            tx.setDestinationAccountNumber(destination.getAccountNumber());
            tx.setDestinationAccountOwnerName(destination.getCustomerName());
            tx.setDestinationAccountType(destination.getAccountType());
            tx.setAmount(amount);
            tx.setStatus(TransactionStatus.SUCCESSFUL);
            tx.setDescription(cleanDescription(description, "Account transfer"));
            tx.setPerformedBy(actor.getId());
            tx.setPerformedByUsername(actor.getUsername());
            tx.setCreatedAt(LocalDateTime.now());

            BankTransaction created = transactionDao.create(tx, ctx);
            auditLogDao.create(new AuditLog(actor.getId(), "TRANSFER_COMPLETED", "TRANSACTION", created.getId(),
                    "Transferred " + MoneyUtil.formatEtb(amount) + " from "
                            + MoneyUtil.maskAccountNumber(source.getAccountNumber()) + " to "
                            + MoneyUtil.maskAccountNumber(destination.getAccountNumber())
                            + " (Ref: " + created.getReferenceNumber() + ")"), ctx);
            return created;
        });

        notifyCustomerAccount(sourceLookup.getCustomerId(), "Transfer Sent",
                "Transferred " + MoneyUtil.formatEtb(amount) + " from "
                        + MoneyUtil.maskAccountNumber(sourceLookup.getAccountNumber())
                        + " to " + MoneyUtil.maskAccountNumber(destLookup.getAccountNumber())
                        + " (Ref: " + saved.getReferenceNumber() + ").",
                "TRANSFER_SENT", saved.getId());
        notifyCustomerAccount(destLookup.getCustomerId(), "Transfer Received",
                "Received " + MoneyUtil.formatEtb(amount) + " into "
                        + MoneyUtil.maskAccountNumber(destLookup.getAccountNumber())
                        + " from " + MoneyUtil.maskAccountNumber(sourceLookup.getAccountNumber())
                        + " (Ref: " + saved.getReferenceNumber() + ").",
                "TRANSFER_RECEIVED", saved.getId());
        return saved;
    }

    private void notifyCustomerAccount(long customerId, String title, String message, String category, long txId) {
        if (notificationService == null || customerDao == null) {
            return;
        }
        customerDao.findById(customerId)
                .filter(c -> c.getUserId() != null)
                .ifPresent(c -> notificationService.notifyUser(
                        c.getUserId(), title, message, category, "TRANSACTION", txId));
    }

    /**
     * Reverses an eligible SUCCESSFUL transaction atomically by creating a compensating record
     * and preserving the original transaction marked as REVERSED (ADMIN or TELLER only).
     */
    public BankTransaction reverseTransaction(long originalTransactionId, String reason) {
        User actor = SessionManager.requireRole(Role.ADMIN, Role.TELLER);
        String cleanReason = cleanDescription(reason, "Authorized reversal");

        return transactionRunner.runInTransaction(ctx -> {
            BankTransaction original = transactionDao.findByIdForUpdate(originalTransactionId, ctx)
                    .orElseThrow(() -> new BusinessException("Original transaction not found."));

            if (original.getReversalOfTransactionId() != null) {
                throw new BusinessException("A reversal transaction cannot itself be reversed.");
            }
            if (original.getStatus() != TransactionStatus.SUCCESSFUL) {
                throw new BusinessException("Only SUCCESSFUL transactions can be reversed (current status: "
                        + original.getStatus() + ").");
            }
            if (transactionDao.existsReversalFor(original.getId(), ctx)) {
                throw new BusinessException("This transaction has already been reversed.");
            }

            BigDecimal amount = MoneyUtil.requirePositive(original.getAmount());
            BankTransaction compensating = new BankTransaction();
            compensating.setAmount(amount);
            compensating.setStatus(TransactionStatus.SUCCESSFUL);
            compensating.setPerformedBy(actor.getId());
            compensating.setPerformedByUsername(actor.getUsername());
            compensating.setReversalOfTransactionId(original.getId());
            compensating.setDescription("Reversal of " + original.getReferenceNumber() + ": " + cleanReason);
            compensating.setCreatedAt(LocalDateTime.now());

            switch (original.getTransactionType()) {
                case DEPOSIT -> {
                    Long destId = original.getDestinationAccountId();
                    if (destId == null) {
                        throw new BusinessException("Original deposit has no destination account.");
                    }
                    Account dest = lockActiveAccount(destId, ctx);
                    if (dest.getBalance().compareTo(amount) < 0) {
                        throw new BusinessException("Cannot reverse deposit: destination account has insufficient balance ("
                                + MoneyUtil.formatEtb(dest.getBalance()) + ").");
                    }
                    accountDao.updateBalance(dest.getId(), MoneyUtil.normalize(dest.getBalance().subtract(amount)), ctx);
                    compensating.setTransactionType(TransactionType.WITHDRAWAL);
                    compensating.setReferenceNumber(generateUniqueReference(TransactionType.WITHDRAWAL));
                    compensating.setSourceAccountId(dest.getId());
                    compensating.setSourceAccountNumber(dest.getAccountNumber());
                    compensating.setSourceAccountOwnerName(dest.getCustomerName());
                    compensating.setSourceAccountType(dest.getAccountType());
                }
                case WITHDRAWAL -> {
                    Long srcId = original.getSourceAccountId();
                    if (srcId == null) {
                        throw new BusinessException("Original withdrawal has no source account.");
                    }
                    Account src = lockActiveAccount(srcId, ctx);
                    accountDao.updateBalance(src.getId(), MoneyUtil.normalize(src.getBalance().add(amount)), ctx);
                    compensating.setTransactionType(TransactionType.DEPOSIT);
                    compensating.setReferenceNumber(generateUniqueReference(TransactionType.DEPOSIT));
                    compensating.setDestinationAccountId(src.getId());
                    compensating.setDestinationAccountNumber(src.getAccountNumber());
                    compensating.setDestinationAccountOwnerName(src.getCustomerName());
                    compensating.setDestinationAccountType(src.getAccountType());
                }
                case TRANSFER -> {
                    Long srcId = original.getSourceAccountId();
                    Long destId = original.getDestinationAccountId();
                    if (srcId == null || destId == null) {
                        throw new BusinessException("Original transfer is missing account references.");
                    }
                    long firstId = Math.min(srcId, destId);
                    long secondId = Math.max(srcId, destId);
                    Account firstLocked = lockActiveAccount(firstId, ctx);
                    Account secondLocked = lockActiveAccount(secondId, ctx);

                    Account originalSource = srcId == firstLocked.getId() ? firstLocked : secondLocked;
                    Account originalDest = destId == firstLocked.getId() ? firstLocked : secondLocked;

                    if (originalDest.getBalance().compareTo(amount) < 0) {
                        throw new BusinessException("Cannot reverse transfer: destination account has insufficient balance ("
                                + MoneyUtil.formatEtb(originalDest.getBalance()) + ").");
                    }

                    accountDao.updateBalance(originalDest.getId(),
                            MoneyUtil.normalize(originalDest.getBalance().subtract(amount)), ctx);
                    accountDao.updateBalance(originalSource.getId(),
                            MoneyUtil.normalize(originalSource.getBalance().add(amount)), ctx);

                    compensating.setTransactionType(TransactionType.TRANSFER);
                    compensating.setReferenceNumber(generateUniqueReference(TransactionType.TRANSFER));
                    compensating.setSourceAccountId(originalDest.getId());
                    compensating.setDestinationAccountId(originalSource.getId());
                    compensating.setSourceAccountNumber(originalDest.getAccountNumber());
                    compensating.setSourceAccountOwnerName(originalDest.getCustomerName());
                    compensating.setSourceAccountType(originalDest.getAccountType());
                    compensating.setDestinationAccountNumber(originalSource.getAccountNumber());
                    compensating.setDestinationAccountOwnerName(originalSource.getCustomerName());
                    compensating.setDestinationAccountType(originalSource.getAccountType());
                }
            }

            transactionDao.updateStatus(original.getId(), TransactionStatus.REVERSED, ctx);
            BankTransaction savedCompensating = transactionDao.create(compensating, ctx);

            auditLogDao.create(new AuditLog(actor.getId(), "TRANSACTION_REVERSED", "TRANSACTION", original.getId(),
                    "Reversed transaction " + original.getReferenceNumber()
                            + " via compensating " + savedCompensating.getReferenceNumber()
                            + " (" + MoneyUtil.formatEtb(amount) + "). Reason: " + cleanReason), ctx);
            return savedCompensating;
        });
    }

    /**
     * Searches transactions while enforcing customer data isolation for CUSTOMER users.
     */
    public List<BankTransaction> searchTransactions(String keyword,
                                                    TransactionType type,
                                                    TransactionStatus status,
                                                    LocalDate startDate,
                                                    LocalDate endDate) {
        User actor = SessionManager.requireAuthenticatedUser();
        Long restrictedCustomerId = null;
        if (actor.getRole() == Role.CUSTOMER) {
            restrictedCustomerId = SessionManager.getCurrentCustomerId();
            if (restrictedCustomerId == null) {
                throw new AuthorizationException("No customer profile linked to current session.");
            }
        }
        return transactionDao.search(keyword, type, status, startDate, endDate, restrictedCustomerId);
    }

    /**
     * Returns transaction history for a specific account, verifying customer ownership when applicable.
     */
    public List<BankTransaction> getTransactionsForAccount(long accountId) {
        User actor = SessionManager.requireAuthenticatedUser();
        Account account = accountDao.findById(accountId)
                .orElseThrow(() -> new BusinessException("Account not found."));
        if (actor.getRole() == Role.CUSTOMER) {
            Long ownId = SessionManager.getCurrentCustomerId();
            if (ownId == null || account.getCustomerId() != ownId) {
                throw new AuthorizationException("Customers may only view transactions for their own accounts.");
            }
        }
        return transactionDao.findByAccountId(accountId);
    }

    private Account lockActiveAccount(long accountId, TransactionContext ctx) {
        Account account = accountDao.findByIdForUpdate(accountId, ctx)
                .orElseThrow(() -> new BusinessException("Account not found."));
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new BusinessException("Account " + account.getAccountNumber()
                    + " is " + account.getStatus() + " and cannot perform financial transactions.");
        }
        return account;
    }

    private String requireAccountNumber(String accountNumber, String label) {
        if (accountNumber == null || accountNumber.trim().isEmpty()) {
            throw new BusinessException(label + " is required.");
        }
        return accountNumber.trim();
    }

    private String cleanDescription(String description, String defaultText) {
        if (description == null || description.trim().isEmpty()) {
            return defaultText;
        }
        String trimmed = description.trim();
        return trimmed.length() > 220 ? trimmed.substring(0, 220) : trimmed;
    }

    private String generateUniqueReference(TransactionType type) {
        for (int i = 0; i < 10; i++) {
            String ref = ReferenceGenerator.generateTransactionReference(type);
            if (transactionDao.findByReferenceNumber(ref).isEmpty()) {
                return ref;
            }
        }
        throw new BusinessException("Could not generate a unique transaction reference.");
    }
}
