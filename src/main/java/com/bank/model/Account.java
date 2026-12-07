package com.bank.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** One row of the accounts table. Money is always BigDecimal, never double. */
public record Account(long id, long customerId, String accountNumber, BigDecimal balance,
                      AccountType type, AccountStatus status, LocalDateTime createdAt) {
}
