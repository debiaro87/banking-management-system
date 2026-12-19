package com.bank.dao;

import com.bank.model.Account;
import com.bank.model.AccountStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface AccountDao {

    Optional<Account> findById(long id);

    Optional<Account> findByIdForUpdate(long id, TransactionContext context);

    Optional<Account> findByAccountNumber(String accountNumber);

    List<Account> findByCustomerId(long customerId);

    List<Account> findAll();

    List<Account> search(String keyword, AccountStatus status);

    Account create(Account account);

    Account create(Account account, TransactionContext context);

    void updateBalance(long accountId, BigDecimal newBalance, TransactionContext context);

    void updateStatus(long accountId, AccountStatus status);

    long countAll();

    long countByStatus(AccountStatus status);

    BigDecimal sumAllBalances();

    BigDecimal sumActiveBalances();
}
