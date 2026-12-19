package com.bank.dao;

import com.bank.model.AuditLog;

import java.time.LocalDate;
import java.util.List;

public interface AuditLogDao {

    AuditLog create(AuditLog log);

    AuditLog create(AuditLog log, TransactionContext context);

    List<AuditLog> search(String keyword, String entityType, LocalDate startDate, LocalDate endDate);
}
