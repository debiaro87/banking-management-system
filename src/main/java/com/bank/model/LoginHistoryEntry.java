package com.bank.model;

import java.time.LocalDateTime;

/**
 * Domain model representing a recorded authentication attempt and session logout time.
 */
public class LoginHistoryEntry {

    private long id;
    private Long userId;
    private String username;
    private AuthMethod authMethod;
    private LoginResult loginResult;
    private String failureReason;
    private LocalDateTime loginAt;
    private LocalDateTime logoutAt;
    private String logoutReason;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public AuthMethod getAuthMethod() { return authMethod; }
    public void setAuthMethod(AuthMethod authMethod) { this.authMethod = authMethod; }

    public LoginResult getLoginResult() { return loginResult; }
    public void setLoginResult(LoginResult loginResult) { this.loginResult = loginResult; }

    public String getFailureReason() { return failureReason; }
    public void setFailureReason(String failureReason) { this.failureReason = failureReason; }

    public LocalDateTime getLoginAt() { return loginAt; }
    public void setLoginAt(LocalDateTime loginAt) { this.loginAt = loginAt; }

    public LocalDateTime getLogoutAt() { return logoutAt; }
    public void setLogoutAt(LocalDateTime logoutAt) { this.logoutAt = logoutAt; }

    public String getLogoutReason() { return logoutReason; }
    public void setLogoutReason(String logoutReason) { this.logoutReason = logoutReason; }
}
