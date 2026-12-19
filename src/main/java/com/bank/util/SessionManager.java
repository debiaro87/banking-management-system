package com.bank.util;

import com.bank.model.Role;
import com.bank.model.User;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;

/**
 * Holds the currently authenticated user session for the desktop application.
 * Tracks activity timestamps for automatic inactivity timeout and enforces service-layer role checks.
 */
public final class SessionManager {

    private static volatile User currentUser;
    private static volatile Long currentCustomerId;
    private static volatile Long currentLoginHistoryId;
    private static volatile Instant lastActivityTime;
    private static volatile int sessionTimeoutMinutes = 15;
    private static volatile Clock clock = Clock.systemUTC();

    private SessionManager() {
    }

    public static void login(User user, Long customerId) {
        login(user, customerId, currentLoginHistoryId, sessionTimeoutMinutes);
    }

    public static void login(User user, Long customerId, Long loginHistoryId, int timeoutMinutes) {
        currentUser = user;
        currentCustomerId = customerId;
        currentLoginHistoryId = loginHistoryId;
        sessionTimeoutMinutes = Math.max(1, timeoutMinutes);
        lastActivityTime = clock.instant();
    }

    public static void logout() {
        currentUser = null;
        currentCustomerId = null;
        currentLoginHistoryId = null;
        lastActivityTime = null;
    }

    public static void touch() {
        if (currentUser != null) {
            lastActivityTime = clock.instant();
        }
    }

    public static boolean isSessionExpired() {
        if (currentUser == null || lastActivityTime == null || sessionTimeoutMinutes <= 0) {
            return false;
        }
        long elapsedSeconds = Duration.between(lastActivityTime, clock.instant()).getSeconds();
        return elapsedSeconds >= sessionTimeoutMinutes * 60L;
    }

    public static void setSessionTimeoutMinutes(int minutes) {
        sessionTimeoutMinutes = Math.max(1, minutes);
    }

    public static int getSessionTimeoutMinutes() {
        return sessionTimeoutMinutes;
    }

    public static Long getCurrentLoginHistoryId() {
        return currentLoginHistoryId;
    }

    public static User getCurrentUser() {
        return currentUser;
    }

    public static Long getCurrentCustomerId() {
        return currentCustomerId;
    }

    public static boolean isAuthenticated() {
        return currentUser != null && !isSessionExpired();
    }

    public static User requireAuthenticatedUser() {
        User user = currentUser;
        if (user == null) {
            throw new AuthorizationException("Authentication is required to perform this action.");
        }
        if (isSessionExpired()) {
            logout();
            throw new AuthorizationException("Your session expired due to inactivity. Please sign in again.");
        }
        touch();
        return user;
    }

    public static User requireRole(Role... allowedRoles) {
        User user = requireAuthenticatedUser();
        boolean permitted = Arrays.stream(allowedRoles).anyMatch(r -> r == user.getRole());
        if (!permitted) {
            throw new AuthorizationException("Access denied for role: " + user.getRole());
        }
        return user;
    }

    static void setClock(Clock customClock) {
        clock = customClock == null ? Clock.systemUTC() : customClock;
    }
}
