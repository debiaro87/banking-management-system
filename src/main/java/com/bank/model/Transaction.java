package com.bank.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * One row of the transactions table. The account ids are Long (not long) because
 * they can be empty: a deposit has no source and a withdrawal has no destination.
 */
public record Transaction(long id, String reference, TransactionType type,
                          Long sourceAccountId, Long destinationAccountId,
                          BigDecimal amount, String description,
                          LocalDateTime date, TransactionStatus status) {
}
