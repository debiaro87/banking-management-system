package com.bank.model;

import java.math.BigDecimal;

/**
 * Summary row for per-account activity within an operational report date range.
 */
public class AccountActivityReportRow {

    private String accountNumber;
    private String customerNumber;
    private String customerName;
    private AccountType accountType;
    private AccountStatus status;
    private BigDecimal currentBalance = BigDecimal.ZERO.setScale(2);
    private long transactionCount;
    private BigDecimal periodVolume = BigDecimal.ZERO.setScale(2);

    public String getAccountNumber() { return accountNumber; }
    public void setAccountNumber(String accountNumber) { this.accountNumber = accountNumber; }

    public String getCustomerNumber() { return customerNumber; }
    public void setCustomerNumber(String customerNumber) { this.customerNumber = customerNumber; }

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public AccountType getAccountType() { return accountType; }
    public void setAccountType(AccountType accountType) { this.accountType = accountType; }

    public AccountStatus getStatus() { return status; }
    public void setStatus(AccountStatus status) { this.status = status; }

    public BigDecimal getCurrentBalance() { return currentBalance; }
    public void setCurrentBalance(BigDecimal currentBalance) { this.currentBalance = currentBalance; }

    public long getTransactionCount() { return transactionCount; }
    public void setTransactionCount(long transactionCount) { this.transactionCount = transactionCount; }

    public BigDecimal getPeriodVolume() { return periodVolume; }
    public void setPeriodVolume(BigDecimal periodVolume) { this.periodVolume = periodVolume; }
}
