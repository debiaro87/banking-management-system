package com.bank.service;

import com.bank.dao.AccountDao;
import com.bank.dao.AuditLogDao;
import com.bank.dao.BackupDao;
import com.bank.dao.BiometricEnrollmentDao;
import com.bank.dao.CustomerDao;
import com.bank.dao.DaoException;
import com.bank.dao.LoginHistoryDao;
import com.bank.dao.NotificationDao;
import com.bank.dao.SystemSettingsDao;
import com.bank.dao.TransactionContext;
import com.bank.dao.TransactionDao;
import com.bank.dao.TransactionRunner;
import com.bank.dao.UserDao;
import com.bank.model.Account;
import com.bank.model.AccountActivityReportRow;
import com.bank.model.AccountStatus;
import com.bank.model.AuditLog;
import com.bank.model.BackupRecord;
import com.bank.model.BankTransaction;
import com.bank.model.BiometricEnrollment;
import com.bank.model.BiometricStatus;
import com.bank.model.Customer;
import com.bank.model.CustomerStatus;
import com.bank.model.LoginHistoryEntry;
import com.bank.model.LoginResult;
import com.bank.model.Notification;
import com.bank.model.Role;
import com.bank.model.TransactionReportSummary;
import com.bank.model.TransactionStatus;
import com.bank.model.TransactionType;
import com.bank.model.User;
import com.bank.model.UserStatus;
import com.bank.util.MoneyUtil;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-memory test double providing typed DAO adapters and transactional snapshot/rollback support.
 */
public class InMemoryBankingStore implements TransactionRunner {

    private Map<Long, User> users = new LinkedHashMap<>();
    private Map<Long, Customer> customers = new LinkedHashMap<>();
    private Map<Long, Account> accounts = new LinkedHashMap<>();
    private Map<Long, BankTransaction> transactions = new LinkedHashMap<>();
    private List<AuditLog> auditLogs = new ArrayList<>();
    private Map<String, String> settings = new LinkedHashMap<>();
    private List<LoginHistoryEntry> loginHistory = new ArrayList<>();
    private Map<Long, Notification> notifications = new LinkedHashMap<>();
    private List<BackupRecord> backupRecords = new ArrayList<>();
    private Map<Long, BiometricEnrollment> biometrics = new LinkedHashMap<>();

    private final AtomicLong userSeq = new AtomicLong(1);
    private final AtomicLong customerSeq = new AtomicLong(1);
    private final AtomicLong accountSeq = new AtomicLong(1);
    private final AtomicLong txSeq = new AtomicLong(1);
    private final AtomicLong auditSeq = new AtomicLong(1);
    private final AtomicLong loginSeq = new AtomicLong(1);
    private final AtomicLong notifSeq = new AtomicLong(1);
    private final AtomicLong backupSeq = new AtomicLong(1);
    private final AtomicLong bioSeq = new AtomicLong(1);

    private boolean failOnTransactionInsert = false;

    public void setFailOnTransactionInsert(boolean failOnTransactionInsert) {
        this.failOnTransactionInsert = failOnTransactionInsert;
    }

    @Override
    public <T> T runInTransaction(Callback<T> callback) {
        Map<Long, User> usersBackup = copyUsers(users);
        Map<Long, Customer> customersBackup = copyCustomers(customers);
        Map<Long, Account> accountsBackup = copyAccounts(accounts);
        Map<Long, BankTransaction> txBackup = copyTransactions(transactions);
        List<AuditLog> auditBackup = new ArrayList<>(auditLogs);
        try {
            return callback.execute(new TransactionContext() {});
        } catch (RuntimeException ex) {
            users = usersBackup;
            customers = customersBackup;
            accounts = accountsBackup;
            transactions = txBackup;
            auditLogs = auditBackup;
            throw ex;
        }
    }

    public UserDao asUserDao() {
        return new UserDao() {
            @Override
            public Optional<User> findById(long id) {
                return Optional.ofNullable(users.get(id)).map(InMemoryBankingStore.this::copyUser);
            }

            @Override
            public Optional<User> findByUsername(String username) {
                return users.values().stream()
                        .filter(u -> u.getUsername().equals(username))
                        .findFirst()
                        .map(InMemoryBankingStore.this::copyUser);
            }

            @Override
            public List<User> findAll() {
                return search(null, null, null);
            }

            @Override
            public List<User> search(String keyword, Role role, UserStatus status) {
                return users.values().stream()
                        .filter(u -> keyword == null || keyword.isBlank() || u.getUsername().contains(keyword.trim()))
                        .filter(u -> role == null || u.getRole() == role)
                        .filter(u -> status == null || u.getStatus() == status)
                        .map(InMemoryBankingStore.this::copyUser)
                        .toList();
            }

            @Override
            public User create(User user) {
                return create(user, null);
            }

            @Override
            public User create(User user, TransactionContext context) {
                User copy = copyUser(user);
                copy.setId(userSeq.getAndIncrement());
                copy.setCreatedAt(LocalDateTime.now());
                copy.setUpdatedAt(LocalDateTime.now());
                users.put(copy.getId(), copy);
                user.setId(copy.getId());
                return copyUser(copy);
            }

            @Override
            public void updateRoleAndStatus(long userId, Role role, UserStatus status) {
                User u = users.get(userId);
                if (u != null) {
                    u.setRole(role);
                    u.setStatus(status);
                }
            }

            @Override
            public void updatePasswordHash(long userId, String passwordHash) {
                User u = users.get(userId);
                if (u != null) {
                    u.setPasswordHash(passwordHash);
                }
            }

            @Override
            public long countAll() {
                return users.size();
            }

            @Override
            public long countByRole(Role role) {
                return users.values().stream().filter(u -> u.getRole() == role).count();
            }
        };
    }

    public CustomerDao asCustomerDao() {
        return new CustomerDao() {
            @Override
            public Optional<Customer> findById(long id) {
                return Optional.ofNullable(customers.get(id)).map(InMemoryBankingStore.this::copyCustomer);
            }

            @Override
            public Optional<Customer> findByUserId(long userId) {
                return customers.values().stream()
                        .filter(c -> c.getUserId() != null && c.getUserId() == userId)
                        .findFirst().map(InMemoryBankingStore.this::copyCustomer);
            }

            @Override
            public Optional<Customer> findByCustomerNumber(String n) {
                return customers.values().stream()
                        .filter(c -> c.getCustomerNumber().equals(n))
                        .findFirst().map(InMemoryBankingStore.this::copyCustomer);
            }

            @Override
            public Optional<Customer> findByPhone(String p) {
                return customers.values().stream()
                        .filter(c -> c.getPhone().equals(p))
                        .findFirst().map(InMemoryBankingStore.this::copyCustomer);
            }

            @Override
            public Optional<Customer> findByEmail(String e) {
                return customers.values().stream()
                        .filter(c -> e != null && e.equals(c.getEmail()))
                        .findFirst().map(InMemoryBankingStore.this::copyCustomer);
            }

            @Override
            public List<Customer> findAll() {
                return search(null);
            }

            @Override
            public List<Customer> search(String keyword) {
                return customers.values().stream()
                        .filter(c -> keyword == null || keyword.isBlank()
                                || c.getFullName().toLowerCase().contains(keyword.trim().toLowerCase())
                                || c.getCustomerNumber().contains(keyword.trim())
                                || c.getPhone().contains(keyword.trim()))
                        .map(InMemoryBankingStore.this::copyCustomer)
                        .toList();
            }

            @Override
            public Customer create(Customer customer) {
                return create(customer, null);
            }

            @Override
            public Customer create(Customer customer, TransactionContext context) {
                Customer copy = copyCustomer(customer);
                copy.setId(customerSeq.getAndIncrement());
                copy.setCreatedAt(LocalDateTime.now());
                copy.setUpdatedAt(LocalDateTime.now());
                customers.put(copy.getId(), copy);
                customer.setId(copy.getId());
                return copyCustomer(copy);
            }

            @Override
            public void update(Customer customer) {
                customers.put(customer.getId(), copyCustomer(customer));
            }

            @Override
            public void updateStatus(long customerId, CustomerStatus status) {
                Customer c = customers.get(customerId);
                if (c != null) {
                    c.setStatus(status);
                }
            }

            @Override
            public long countAll() {
                return customers.size();
            }

            @Override
            public long countActive() {
                return customers.values().stream().filter(c -> c.getStatus() == CustomerStatus.ACTIVE).count();
            }
        };
    }

    public AccountDao asAccountDao() {
        return new AccountDao() {
            @Override
            public Optional<Account> findById(long id) {
                return Optional.ofNullable(accounts.get(id)).map(InMemoryBankingStore.this::copyAccount);
            }

            @Override
            public Optional<Account> findByIdForUpdate(long id, TransactionContext ctx) {
                return findById(id);
            }

            @Override
            public Optional<Account> findByAccountNumber(String n) {
                return accounts.values().stream()
                        .filter(a -> a.getAccountNumber().equals(n))
                        .findFirst().map(InMemoryBankingStore.this::copyAccount);
            }

            @Override
            public List<Account> findByCustomerId(long cid) {
                return accounts.values().stream()
                        .filter(a -> a.getCustomerId() == cid)
                        .map(InMemoryBankingStore.this::copyAccount).toList();
            }

            @Override
            public List<Account> findAll() {
                return search(null, null);
            }

            @Override
            public List<Account> search(String k, AccountStatus s) {
                return accounts.values().stream()
                        .filter(a -> k == null || k.isBlank() || a.getAccountNumber().contains(k.trim()))
                        .filter(a -> s == null || a.getStatus() == s)
                        .map(InMemoryBankingStore.this::copyAccount).toList();
            }

            @Override
            public Account create(Account a) {
                return create(a, null);
            }

            @Override
            public Account create(Account a, TransactionContext ctx) {
                Account copy = copyAccount(a);
                copy.setId(accountSeq.getAndIncrement());
                copy.setCreatedAt(LocalDateTime.now());
                accounts.put(copy.getId(), copy);
                a.setId(copy.getId());
                return copyAccount(copy);
            }

            @Override
            public void updateBalance(long id, BigDecimal bal, TransactionContext ctx) {
                Account a = accounts.get(id);
                if (a == null) {
                    throw new DaoException("Account missing");
                }
                a.setBalance(MoneyUtil.normalize(bal));
            }

            @Override
            public void updateStatus(long id, AccountStatus st) {
                Account a = accounts.get(id);
                if (a != null) {
                    a.setStatus(st);
                }
            }

            @Override
            public long countAll() {
                return accounts.size();
            }

            @Override
            public long countByStatus(AccountStatus st) {
                return accounts.values().stream().filter(a -> a.getStatus() == st).count();
            }

            @Override
            public BigDecimal sumAllBalances() {
                return accounts.values().stream()
                        .filter(a -> a.getStatus() != AccountStatus.CLOSED)
                        .map(Account::getBalance)
                        .reduce(MoneyUtil.ZERO, BigDecimal::add);
            }

            @Override
            public BigDecimal sumActiveBalances() {
                return accounts.values().stream()
                        .filter(a -> a.getStatus() == AccountStatus.ACTIVE)
                        .map(Account::getBalance)
                        .reduce(MoneyUtil.ZERO, BigDecimal::add);
            }
        };
    }

    public TransactionDao asTransactionDao() {
        return new TransactionDao() {
            @Override
            public Optional<BankTransaction> findById(long id) {
                return Optional.ofNullable(transactions.get(id)).map(InMemoryBankingStore.this::copyTx);
            }

            @Override
            public Optional<BankTransaction> findByIdForUpdate(long id, TransactionContext ctx) {
                return findById(id);
            }

            @Override
            public Optional<BankTransaction> findByReferenceNumber(String ref) {
                return transactions.values().stream()
                        .filter(t -> t.getReferenceNumber().equals(ref))
                        .findFirst().map(InMemoryBankingStore.this::copyTx);
            }

            @Override
            public boolean existsReversalFor(long origId, TransactionContext ctx) {
                return transactions.values().stream()
                        .anyMatch(t -> t.getReversalOfTransactionId() != null && t.getReversalOfTransactionId() == origId);
            }

            @Override
            public BankTransaction create(BankTransaction tx, TransactionContext ctx) {
                if (failOnTransactionInsert) {
                    throw new DaoException("Simulated database failure on transaction insert");
                }
                BankTransaction copy = copyTx(tx);
                copy.setId(txSeq.getAndIncrement());
                if (copy.getCreatedAt() == null) {
                    copy.setCreatedAt(LocalDateTime.now());
                }
                transactions.put(copy.getId(), copy);
                tx.setId(copy.getId());
                return copyTx(copy);
            }

            @Override
            public void updateStatus(long id, TransactionStatus status, TransactionContext ctx) {
                BankTransaction t = transactions.get(id);
                if (t != null) {
                    t.setStatus(status);
                }
            }

            @Override
            public List<BankTransaction> findByAccountId(long accountId) {
                return transactions.values().stream()
                        .filter(t -> (t.getSourceAccountId() != null && t.getSourceAccountId() == accountId)
                                || (t.getDestinationAccountId() != null && t.getDestinationAccountId() == accountId))
                        .map(InMemoryBankingStore.this::copyTx).toList();
            }

            @Override
            public List<BankTransaction> search(String keyword, TransactionType type, TransactionStatus status,
                                                LocalDate startDate, LocalDate endDate, Long customerId) {
                return transactions.values().stream()
                        .filter(t -> {
                            if (customerId == null) {
                                return true;
                            }
                            boolean srcOwned = t.getSourceAccountId() != null
                                    && accounts.get(t.getSourceAccountId()) != null
                                    && accounts.get(t.getSourceAccountId()).getCustomerId() == customerId;
                            boolean dstOwned = t.getDestinationAccountId() != null
                                    && accounts.get(t.getDestinationAccountId()) != null
                                    && accounts.get(t.getDestinationAccountId()).getCustomerId() == customerId;
                            return srcOwned || dstOwned;
                        })
                        .filter(t -> {
                            if (keyword == null || keyword.isBlank()) {
                                return true;
                            }
                            String k = keyword.trim().toLowerCase();
                            return (t.getReferenceNumber() != null && t.getReferenceNumber().toLowerCase().contains(k))
                                    || (t.getSourceAccountNumber() != null && t.getSourceAccountNumber().toLowerCase().contains(k))
                                    || (t.getDestinationAccountNumber() != null && t.getDestinationAccountNumber().toLowerCase().contains(k));
                        })
                        .filter(t -> type == null || t.getTransactionType() == type)
                        .filter(t -> status == null || t.getStatus() == status)
                        .filter(t -> startDate == null || !t.getCreatedAt().toLocalDate().isBefore(startDate))
                        .filter(t -> endDate == null || !t.getCreatedAt().toLocalDate().isAfter(endDate))
                        .map(InMemoryBankingStore.this::copyTx).toList();
            }

            @Override
            public TransactionReportSummary generateSummary(LocalDate startDate, LocalDate endDate) {
                TransactionReportSummary s = new TransactionReportSummary();
                s.setStartDate(startDate);
                s.setEndDate(endDate);
                BigDecimal dep = MoneyUtil.ZERO, wdr = MoneyUtil.ZERO, trf = MoneyUtil.ZERO, rev = MoneyUtil.ZERO, failAmt = MoneyUtil.ZERO;
                long total = 0, succ = 0, revCount = 0, failCount = 0;
                for (BankTransaction t : transactions.values()) {
                    LocalDate d = t.getCreatedAt().toLocalDate();
                    if (d.isBefore(startDate) || d.isAfter(endDate)) {
                        continue;
                    }
                    total++;
                    if (t.getStatus() == TransactionStatus.SUCCESSFUL && t.getReversalOfTransactionId() == null) {
                        succ++;
                        if (t.getTransactionType() == TransactionType.DEPOSIT) {
                            dep = dep.add(t.getAmount());
                        } else if (t.getTransactionType() == TransactionType.WITHDRAWAL) {
                            wdr = wdr.add(t.getAmount());
                        } else if (t.getTransactionType() == TransactionType.TRANSFER) {
                            trf = trf.add(t.getAmount());
                        }
                    } else if (t.getStatus() == TransactionStatus.REVERSED) {
                        revCount++;
                        rev = rev.add(t.getAmount());
                    } else if (t.getStatus() == TransactionStatus.FAILED) {
                        failCount++;
                        failAmt = failAmt.add(t.getAmount());
                    }
                }
                s.setTotalTransactions(total);
                s.setSuccessfulCount(succ);
                s.setReversedCount(revCount);
                s.setFailedCount(failCount);
                s.setDepositTotal(MoneyUtil.normalize(dep));
                s.setWithdrawalTotal(MoneyUtil.normalize(wdr));
                s.setTransferTotal(MoneyUtil.normalize(trf));
                s.setSuccessfulTotal(MoneyUtil.normalize(dep.add(wdr).add(trf)));
                s.setReversedTotal(MoneyUtil.normalize(rev));
                s.setFailedTotal(MoneyUtil.normalize(failAmt));
                s.setNetCashFlow(MoneyUtil.normalize(dep.subtract(wdr)));
                return s;
            }

            @Override
            public List<AccountActivityReportRow> generateAccountActivityReport(LocalDate startDate, LocalDate endDate) {
                List<AccountActivityReportRow> rows = new ArrayList<>();
                for (Account a : accounts.values()) {
                    AccountActivityReportRow row = new AccountActivityReportRow();
                    row.setAccountNumber(a.getAccountNumber());
                    Customer c = customers.get(a.getCustomerId());
                    row.setCustomerNumber(c != null ? c.getCustomerNumber() : a.getCustomerNumber());
                    row.setCustomerName(c != null ? c.getFullName() : a.getCustomerName());
                    row.setAccountType(a.getAccountType());
                    row.setStatus(a.getStatus());
                    row.setCurrentBalance(a.getBalance());
                    long count = 0;
                    BigDecimal vol = MoneyUtil.ZERO;
                    for (BankTransaction t : transactions.values()) {
                        LocalDate d = t.getCreatedAt().toLocalDate();
                        if (d.isBefore(startDate) || d.isAfter(endDate)) continue;
                        if (t.getStatus() == TransactionStatus.SUCCESSFUL && t.getReversalOfTransactionId() == null
                                && ((t.getSourceAccountId() != null && t.getSourceAccountId() == a.getId())
                                || (t.getDestinationAccountId() != null && t.getDestinationAccountId() == a.getId()))) {
                            count++;
                            vol = vol.add(t.getAmount());
                        }
                    }
                    row.setTransactionCount(count);
                    row.setPeriodVolume(MoneyUtil.normalize(vol));
                    rows.add(row);
                }
                return rows;
            }
        };
    }

    public AuditLogDao asAuditLogDao() {
        return new AuditLogDao() {
            @Override
            public AuditLog create(AuditLog log) {
                return create(log, null);
            }

            @Override
            public AuditLog create(AuditLog log, TransactionContext context) {
                AuditLog copy = new AuditLog(log.getUserId(), log.getAction(), log.getEntityType(),
                        log.getEntityId(), log.getDetails());
                copy.setId(auditSeq.getAndIncrement());
                copy.setCreatedAt(LocalDateTime.now());
                auditLogs.add(copy);
                return copy;
            }

            @Override
            public List<AuditLog> search(String keyword, String entityType, LocalDate startDate, LocalDate endDate) {
                return new ArrayList<>(auditLogs);
            }
        };
    }

    public SystemSettingsDao asSystemSettingsDao() {
        return new SystemSettingsDao() {
            @Override
            public Map<String, String> loadAll() {
                return new LinkedHashMap<>(settings);
            }

            @Override
            public void saveAll(Map<String, String> newSettings, Long updatedByUserId) {
                settings.putAll(newSettings);
            }

            @Override
            public void seedDefaultsIfAbsent(Map<String, String> defaults) {
                defaults.forEach((k, v) -> settings.putIfAbsent(k, v));
            }
        };
    }

    public LoginHistoryDao asLoginHistoryDao() {
        return new LoginHistoryDao() {
            @Override
            public LoginHistoryEntry recordLogin(LoginHistoryEntry entry) {
                entry.setId(loginSeq.getAndIncrement());
                if (entry.getLoginAt() == null) {
                    entry.setLoginAt(LocalDateTime.now());
                }
                loginHistory.add(entry);
                return entry;
            }

            @Override
            public void recordLogout(long loginHistoryId, String logoutReason) {
                loginHistory.stream()
                        .filter(e -> e.getId() == loginHistoryId)
                        .findFirst()
                        .ifPresent(e -> {
                            e.setLogoutAt(LocalDateTime.now());
                            e.setLogoutReason(logoutReason);
                        });
            }

            @Override
            public List<LoginHistoryEntry> search(String keyword, LoginResult result, LocalDate startDate, LocalDate endDate) {
                List<LoginHistoryEntry> out = new ArrayList<>();
                for (int i = loginHistory.size() - 1; i >= 0; i--) {
                    LoginHistoryEntry e = loginHistory.get(i);
                    if (keyword != null && !keyword.isBlank() && !e.getUsername().contains(keyword.trim())) continue;
                    if (result != null && e.getLoginResult() != result) continue;
                    if (startDate != null && e.getLoginAt().toLocalDate().isBefore(startDate)) continue;
                    if (endDate != null && e.getLoginAt().toLocalDate().isAfter(endDate)) continue;
                    out.add(e);
                }
                return out;
            }

            @Override
            public int countRecentConsecutiveFailures(String username, int maxRowsToInspect) {
                int count = 0;
                int inspected = 0;
                for (int i = loginHistory.size() - 1; i >= 0 && inspected < maxRowsToInspect; i--) {
                    LoginHistoryEntry e = loginHistory.get(i);
                    if (!e.getUsername().equals(username)) continue;
                    inspected++;
                    if (e.getLoginResult() == LoginResult.SUCCESS) break;
                    if (e.getLoginResult() == LoginResult.FAILED) count++;
                }
                return count;
            }
        };
    }

    public NotificationDao asNotificationDao() {
        return new NotificationDao() {
            @Override
            public Notification create(Notification notification) {
                notification.setId(notifSeq.getAndIncrement());
                if (notification.getCreatedAt() == null) notification.setCreatedAt(LocalDateTime.now());
                notifications.put(notification.getId(), notification);
                return notification;
            }

            @Override
            public Optional<Notification> findById(long id) {
                return Optional.ofNullable(notifications.get(id));
            }

            @Override
            public List<Notification> findByUserId(long userId, boolean unreadOnly) {
                return notifications.values().stream()
                        .filter(n -> n.getUserId() == userId)
                        .filter(n -> !unreadOnly || !n.isRead())
                        .sorted((a, b) -> Long.compare(b.getId(), a.getId()))
                        .toList();
            }

            @Override
            public long countUnreadByUserId(long userId) {
                return notifications.values().stream()
                        .filter(n -> n.getUserId() == userId && !n.isRead()).count();
            }

            @Override
            public void markAsRead(long notificationId, long userId) {
                Notification n = notifications.get(notificationId);
                if (n != null && n.getUserId() == userId) {
                    n.setRead(true);
                    n.setReadAt(LocalDateTime.now());
                }
            }

            @Override
            public void markAllAsRead(long userId) {
                notifications.values().stream()
                        .filter(n -> n.getUserId() == userId && !n.isRead())
                        .forEach(n -> {
                            n.setRead(true);
                            n.setReadAt(LocalDateTime.now());
                        });
            }
        };
    }

    public BackupDao asBackupDao() {
        return new BackupDao() {
            @Override
            public BackupRecord create(BackupRecord record) {
                record.setId(backupSeq.getAndIncrement());
                if (record.getCreatedAt() == null) record.setCreatedAt(LocalDateTime.now());
                backupRecords.add(0, record);
                return record;
            }

            @Override
            public List<BackupRecord> findAll() {
                return new ArrayList<>(backupRecords);
            }
        };
    }

    public BiometricEnrollmentDao asBiometricEnrollmentDao() {
        return new BiometricEnrollmentDao() {
            @Override
            public Optional<BiometricEnrollment> findByUserId(long userId) {
                return Optional.ofNullable(biometrics.get(userId));
            }

            @Override
            public BiometricEnrollment upsert(BiometricEnrollment enrollment) {
                if (enrollment.getId() == 0) enrollment.setId(bioSeq.getAndIncrement());
                enrollment.setEnrolledAt(LocalDateTime.now());
                enrollment.setUpdatedAt(LocalDateTime.now());
                biometrics.put(enrollment.getUserId(), enrollment);
                return enrollment;
            }

            @Override
            public void updateStatus(long userId, BiometricStatus status) {
                BiometricEnrollment b = biometrics.get(userId);
                if (b != null) b.setStatus(status);
            }
        };
    }

    private User copyUser(User u) {
        return new User(u.getId(), u.getUsername(), u.getPasswordHash(), u.getRole(), u.getStatus(),
                u.getCreatedAt(), u.getUpdatedAt());
    }

    private Customer copyCustomer(Customer c) {
        Customer n = new Customer();
        n.setId(c.getId());
        n.setUserId(c.getUserId());
        n.setCustomerNumber(c.getCustomerNumber());
        n.setFullName(c.getFullName());
        n.setPhone(c.getPhone());
        n.setEmail(c.getEmail());
        n.setAddress(c.getAddress());
        n.setStatus(c.getStatus());
        n.setCreatedAt(c.getCreatedAt());
        n.setUpdatedAt(c.getUpdatedAt());
        return n;
    }

    private Account copyAccount(Account a) {
        Account n = new Account();
        n.setId(a.getId());
        n.setCustomerId(a.getCustomerId());
        n.setAccountNumber(a.getAccountNumber());
        n.setAccountType(a.getAccountType());
        n.setBalance(a.getBalance());
        n.setStatus(a.getStatus());
        n.setCreatedAt(a.getCreatedAt());
        n.setUpdatedAt(a.getUpdatedAt());
        n.setCustomerName(a.getCustomerName());
        n.setCustomerNumber(a.getCustomerNumber());
        return n;
    }

    private BankTransaction copyTx(BankTransaction t) {
        BankTransaction n = new BankTransaction();
        n.setId(t.getId());
        n.setReferenceNumber(t.getReferenceNumber());
        n.setTransactionType(t.getTransactionType());
        n.setSourceAccountId(t.getSourceAccountId());
        n.setDestinationAccountId(t.getDestinationAccountId());
        n.setAmount(t.getAmount());
        n.setStatus(t.getStatus());
        n.setDescription(t.getDescription());
        n.setPerformedBy(t.getPerformedBy());
        n.setReversalOfTransactionId(t.getReversalOfTransactionId());
        n.setCreatedAt(t.getCreatedAt());
        n.setSourceAccountNumber(t.getSourceAccountNumber());
        n.setSourceAccountOwnerName(t.getSourceAccountOwnerName());
        n.setSourceAccountType(t.getSourceAccountType());
        n.setDestinationAccountNumber(t.getDestinationAccountNumber());
        n.setDestinationAccountOwnerName(t.getDestinationAccountOwnerName());
        n.setDestinationAccountType(t.getDestinationAccountType());
        n.setPerformedByUsername(t.getPerformedByUsername());
        return n;
    }

    private Map<Long, User> copyUsers(Map<Long, User> src) {
        Map<Long, User> m = new LinkedHashMap<>();
        src.forEach((k, v) -> m.put(k, copyUser(v)));
        return m;
    }

    private Map<Long, Customer> copyCustomers(Map<Long, Customer> src) {
        Map<Long, Customer> m = new LinkedHashMap<>();
        src.forEach((k, v) -> m.put(k, copyCustomer(v)));
        return m;
    }

    private Map<Long, Account> copyAccounts(Map<Long, Account> src) {
        Map<Long, Account> m = new LinkedHashMap<>();
        src.forEach((k, v) -> m.put(k, copyAccount(v)));
        return m;
    }

    private Map<Long, BankTransaction> copyTransactions(Map<Long, BankTransaction> src) {
        Map<Long, BankTransaction> m = new LinkedHashMap<>();
        src.forEach((k, v) -> m.put(k, copyTx(v)));
        return m;
    }
}
