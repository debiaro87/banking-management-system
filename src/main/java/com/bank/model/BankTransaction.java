package com.bank.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Domain model representing a financial transaction record.
 * Completed transactions are immutable; reversals create a new linked record.
 */
public class BankTransaction {

    private long id;
    private String referenceNumber;
    private TransactionType transactionType;
    private Long sourceAccountId;
    private Long destinationAccountId;
    private BigDecimal amount;
    private TransactionStatus status;
    private String description;
    private long performedBy;
    private Long reversalOfTransactionId;
    private LocalDateTime createdAt;

    // Optional joined display fields for history tables and receipts
    private String sourceAccountNumber;
    private String sourceAccountOwnerName;
    private AccountType sourceAccountType;
    private String destinationAccountNumber;
    private String destinationAccountOwnerName;
    private AccountType destinationAccountType;
    private String performedByUsername;

    public BankTransaction() {
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getReferenceNumber() {
        return referenceNumber;
    }

    public void setReferenceNumber(String referenceNumber) {
        this.referenceNumber = referenceNumber;
    }

    public TransactionType getTransactionType() {
        return transactionType;
    }

    public void setTransactionType(TransactionType transactionType) {
        this.transactionType = transactionType;
    }

    public Long getSourceAccountId() {
        return sourceAccountId;
    }

    public void setSourceAccountId(Long sourceAccountId) {
        this.sourceAccountId = sourceAccountId;
    }

    public Long getDestinationAccountId() {
        return destinationAccountId;
    }

    public void setDestinationAccountId(Long destinationAccountId) {
        this.destinationAccountId = destinationAccountId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public TransactionStatus getStatus() {
        return status;
    }

    public void setStatus(TransactionStatus status) {
        this.status = status;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public long getPerformedBy() {
        return performedBy;
    }

    public void setPerformedBy(long performedBy) {
        this.performedBy = performedBy;
    }

    public Long getReversalOfTransactionId() {
        return reversalOfTransactionId;
    }

    public void setReversalOfTransactionId(Long reversalOfTransactionId) {
        this.reversalOfTransactionId = reversalOfTransactionId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getSourceAccountNumber() {
        return sourceAccountNumber;
    }

    public void setSourceAccountNumber(String sourceAccountNumber) {
        this.sourceAccountNumber = sourceAccountNumber;
    }

    public String getSourceAccountOwnerName() {
        return sourceAccountOwnerName;
    }

    public void setSourceAccountOwnerName(String sourceAccountOwnerName) {
        this.sourceAccountOwnerName = sourceAccountOwnerName;
    }

    public AccountType getSourceAccountType() {
        return sourceAccountType;
    }

    public void setSourceAccountType(AccountType sourceAccountType) {
        this.sourceAccountType = sourceAccountType;
    }

    public String getDestinationAccountNumber() {
        return destinationAccountNumber;
    }

    public void setDestinationAccountNumber(String destinationAccountNumber) {
        this.destinationAccountNumber = destinationAccountNumber;
    }

    public String getDestinationAccountOwnerName() {
        return destinationAccountOwnerName;
    }

    public void setDestinationAccountOwnerName(String destinationAccountOwnerName) {
        this.destinationAccountOwnerName = destinationAccountOwnerName;
    }

    public AccountType getDestinationAccountType() {
        return destinationAccountType;
    }

    public void setDestinationAccountType(AccountType destinationAccountType) {
        this.destinationAccountType = destinationAccountType;
    }

    public String getPerformedByUsername() {
        return performedByUsername;
    }

    public void setPerformedByUsername(String performedByUsername) {
        this.performedByUsername = performedByUsername;
    }
}
