package com.bank.dao;

import com.bank.model.AccountActivityReportRow;
import com.bank.model.BankTransaction;
import com.bank.model.TransactionReportSummary;
import com.bank.model.TransactionStatus;
import com.bank.model.TransactionType;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TransactionDao {

    Optional<BankTransaction> findById(long id);

    Optional<BankTransaction> findByIdForUpdate(long id, TransactionContext context);

    Optional<BankTransaction> findByReferenceNumber(String referenceNumber);

    boolean existsReversalFor(long originalTransactionId, TransactionContext context);

    BankTransaction create(BankTransaction transaction, TransactionContext context);

    void updateStatus(long transactionId, TransactionStatus status, TransactionContext context);

    List<BankTransaction> findByAccountId(long accountId);

    List<BankTransaction> search(String keyword,
                                 TransactionType type,
                                 TransactionStatus status,
                                 LocalDate startDate,
                                 LocalDate endDate,
                                 Long customerId);

    TransactionReportSummary generateSummary(LocalDate startDate, LocalDate endDate);

    List<AccountActivityReportRow> generateAccountActivityReport(LocalDate startDate, LocalDate endDate);
}
