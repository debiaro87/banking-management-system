package com.bank.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Summary report model aggregating transaction activity over a date range.
 * Totals separate successful non-reversed activity from reversed records so figures do not double-count.
 */
public class TransactionReportSummary {

    private LocalDate startDate;
    private LocalDate endDate;
    private long totalTransactions;
    private long successfulCount;
    private long reversedCount;
    private long failedCount;
    private BigDecimal depositTotal = BigDecimal.ZERO.setScale(2);
    private BigDecimal withdrawalTotal = BigDecimal.ZERO.setScale(2);
    private BigDecimal transferTotal = BigDecimal.ZERO.setScale(2);
    private BigDecimal successfulTotal = BigDecimal.ZERO.setScale(2);
    private BigDecimal reversedTotal = BigDecimal.ZERO.setScale(2);
    private BigDecimal failedTotal = BigDecimal.ZERO.setScale(2);
    private BigDecimal netCashFlow = BigDecimal.ZERO.setScale(2);

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public long getTotalTransactions() {
        return totalTransactions;
    }

    public void setTotalTransactions(long totalTransactions) {
        this.totalTransactions = totalTransactions;
    }

    public long getSuccessfulCount() {
        return successfulCount;
    }

    public void setSuccessfulCount(long successfulCount) {
        this.successfulCount = successfulCount;
    }

    public long getReversedCount() {
        return reversedCount;
    }

    public void setReversedCount(long reversedCount) {
        this.reversedCount = reversedCount;
    }

    public long getFailedCount() {
        return failedCount;
    }

    public void setFailedCount(long failedCount) {
        this.failedCount = failedCount;
    }

    public BigDecimal getDepositTotal() {
        return depositTotal;
    }

    public void setDepositTotal(BigDecimal depositTotal) {
        this.depositTotal = depositTotal;
    }

    public BigDecimal getWithdrawalTotal() {
        return withdrawalTotal;
    }

    public void setWithdrawalTotal(BigDecimal withdrawalTotal) {
        this.withdrawalTotal = withdrawalTotal;
    }

    public BigDecimal getTransferTotal() {
        return transferTotal;
    }

    public void setTransferTotal(BigDecimal transferTotal) {
        this.transferTotal = transferTotal;
    }

    public BigDecimal getSuccessfulTotal() {
        return successfulTotal;
    }

    public void setSuccessfulTotal(BigDecimal successfulTotal) {
        this.successfulTotal = successfulTotal;
    }

    public BigDecimal getReversedTotal() {
        return reversedTotal;
    }

    public void setReversedTotal(BigDecimal reversedTotal) {
        this.reversedTotal = reversedTotal;
    }

    public BigDecimal getFailedTotal() {
        return failedTotal;
    }

    public void setFailedTotal(BigDecimal failedTotal) {
        this.failedTotal = failedTotal;
    }

    public BigDecimal getNetCashFlow() {
        return netCashFlow;
    }

    public void setNetCashFlow(BigDecimal netCashFlow) {
        this.netCashFlow = netCashFlow;
    }
}
