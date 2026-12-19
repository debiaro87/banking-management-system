package com.bank.service;

import com.bank.dao.AuditLogDao;
import com.bank.dao.JdbcAuditLogDao;
import com.bank.model.AuditLog;
import com.bank.model.Role;
import com.bank.util.SessionManager;

import java.time.LocalDate;
import java.util.List;

/**
 * Provides authorized read access to the system audit trail (ADMIN and MANAGER only).
 */
public class AuditLogService {

    private final AuditLogDao auditLogDao;

    public AuditLogService() {
        this(new JdbcAuditLogDao());
    }

    public AuditLogService(AuditLogDao auditLogDao) {
        this.auditLogDao = auditLogDao;
    }

    public List<AuditLog> searchAuditLogs(String keyword, String entityType, LocalDate startDate, LocalDate endDate) {
        SessionManager.requireRole(Role.ADMIN, Role.MANAGER);
        return auditLogDao.search(keyword, entityType, startDate, endDate);
    }
}
