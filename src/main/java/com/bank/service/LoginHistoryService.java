package com.bank.service;

import com.bank.dao.JdbcLoginHistoryDao;
import com.bank.dao.LoginHistoryDao;
import com.bank.model.LoginHistoryEntry;
import com.bank.model.LoginResult;
import com.bank.model.Role;
import com.bank.util.SessionManager;

import java.time.LocalDate;
import java.util.List;

/**
 * Provides administrator access to recorded login and logout history.
 */
public class LoginHistoryService {

    private final LoginHistoryDao loginHistoryDao;

    public LoginHistoryService() {
        this(new JdbcLoginHistoryDao());
    }

    public LoginHistoryService(LoginHistoryDao loginHistoryDao) {
        this.loginHistoryDao = loginHistoryDao;
    }

    public List<LoginHistoryEntry> searchLoginHistory(String keyword, LoginResult result,
                                                      LocalDate startDate, LocalDate endDate) {
        SessionManager.requireRole(Role.ADMIN);
        return loginHistoryDao.search(keyword, result, startDate, endDate);
    }
}
