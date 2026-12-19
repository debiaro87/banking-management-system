package com.bank.dao;

import com.bank.model.LoginHistoryEntry;
import com.bank.model.LoginResult;

import java.time.LocalDate;
import java.util.List;

public interface LoginHistoryDao {

    LoginHistoryEntry recordLogin(LoginHistoryEntry entry);

    void recordLogout(long loginHistoryId, String logoutReason);

    List<LoginHistoryEntry> search(String keyword, LoginResult result, LocalDate startDate, LocalDate endDate);

    int countRecentConsecutiveFailures(String username, int maxRowsToInspect);
}
