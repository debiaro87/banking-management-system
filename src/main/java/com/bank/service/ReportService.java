package com.bank.service;

import com.bank.dao.AccountDao;
import com.bank.dao.CustomerDao;
import com.bank.dao.JdbcAccountDao;
import com.bank.dao.JdbcCustomerDao;
import com.bank.dao.JdbcTransactionDao;
import com.bank.dao.TransactionDao;
import com.bank.model.AccountActivityReportRow;
import com.bank.model.AccountStatus;
import com.bank.model.Role;
import com.bank.model.TransactionReportSummary;
import com.bank.util.BusinessException;
import com.bank.util.SessionManager;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * Generates operational summaries and daily/weekly/monthly transaction reports.
 * Restricted to Bank Manager and Administrator roles.
 */
public class ReportService {

    private final TransactionDao transactionDao;
    private final CustomerDao customerDao;
    private final AccountDao accountDao;

    public ReportService() {
        this(new JdbcTransactionDao(), new JdbcCustomerDao(), new JdbcAccountDao());
    }

    public ReportService(TransactionDao transactionDao, CustomerDao customerDao, AccountDao accountDao) {
        this.transactionDao = transactionDao;
        this.customerDao = customerDao;
        this.accountDao = accountDao;
    }

    public TransactionReportSummary getDailyReport(LocalDate date) {
        LocalDate target = date == null ? LocalDate.now() : date;
        return getCustomReport(target, target);
    }

    public TransactionReportSummary getWeeklyReport(LocalDate endDate) {
        LocalDate end = endDate == null ? LocalDate.now() : endDate;
        LocalDate start = end.minusDays(6);
        return getCustomReport(start, end);
    }

    public TransactionReportSummary getMonthlyReport(YearMonth month) {
        YearMonth target = month == null ? YearMonth.now() : month;
        return getCustomReport(target.atDay(1), target.atEndOfMonth());
    }

    public TransactionReportSummary getCustomReport(LocalDate startDate, LocalDate endDate) {
        SessionManager.requireRole(Role.MANAGER, Role.ADMIN);
        if (startDate == null || endDate == null) {
            throw new BusinessException("Start date and end date are required.");
        }
        if (startDate.isAfter(endDate)) {
            throw new BusinessException("Start date cannot be after end date.");
        }
        return transactionDao.generateSummary(startDate, endDate);
    }

    public long getTotalCustomers() {
        SessionManager.requireRole(Role.MANAGER, Role.ADMIN);
        return customerDao.countAll();
    }

    public long getActiveCustomers() {
        SessionManager.requireRole(Role.MANAGER, Role.ADMIN);
        return customerDao.countActive();
    }

    public long getTotalAccounts() {
        SessionManager.requireRole(Role.MANAGER, Role.ADMIN);
        return accountDao.countAll();
    }

    public long getActiveAccounts() {
        SessionManager.requireRole(Role.MANAGER, Role.ADMIN);
        return accountDao.countByStatus(AccountStatus.ACTIVE);
    }

    public BigDecimal getTotalSystemBalance() {
        SessionManager.requireRole(Role.MANAGER, Role.ADMIN);
        return accountDao.sumActiveBalances();
    }

    public List<AccountActivityReportRow> getAccountActivityReport(LocalDate startDate, LocalDate endDate) {
        SessionManager.requireRole(Role.MANAGER, Role.ADMIN);
        if (startDate == null || endDate == null) {
            throw new BusinessException("Start date and end date are required.");
        }
        if (startDate.isAfter(endDate)) {
            throw new BusinessException("Start date cannot be after end date.");
        }
        return transactionDao.generateAccountActivityReport(startDate, endDate);
    }
}
