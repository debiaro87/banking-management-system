package com.bank.model;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Strongly typed application configuration backed by the system_settings table.
 */
public class SystemSettings {

    public static final String KEY_BANK_NAME = "bank.name";
    public static final String KEY_BANK_CONTACT = "bank.contact";
    public static final String KEY_BANK_ADDRESS = "bank.address";
    public static final String KEY_APP_NAME = "app.name";
    public static final String KEY_APP_VERSION = "app.version";
    public static final String KEY_CURRENCY_DISPLAY = "currency.display";

    public static final String KEY_MIN_DEPOSIT = "tx.min_deposit";
    public static final String KEY_MAX_DEPOSIT = "tx.max_deposit";
    public static final String KEY_MIN_WITHDRAWAL = "tx.min_withdrawal";
    public static final String KEY_MAX_WITHDRAWAL = "tx.max_withdrawal";
    public static final String KEY_MIN_TRANSFER = "tx.min_transfer";
    public static final String KEY_MAX_TRANSFER = "tx.max_transfer";

    public static final String KEY_SESSION_TIMEOUT_MINUTES = "security.session_timeout_minutes";
    public static final String KEY_PASSWORD_MIN_LENGTH = "security.password_min_length";
    public static final String KEY_PASSWORD_REQUIRE_SPECIAL = "security.password_require_special";
    public static final String KEY_MAX_LOGIN_ATTEMPTS = "security.max_login_attempts";

    private String bankName = "Banking Management System";
    private String bankContact = "+251-11-000-0000 | support@bms-demo.et";
    private String bankAddress = "Addis Ababa, Ethiopia";
    private String appName = "Banking Management System";
    private String appVersion = "1.1.0";
    private String currencyDisplay = "ETB";

    private BigDecimal minDeposit = new BigDecimal("1.00");
    private BigDecimal maxDeposit = new BigDecimal("500000.00");
    private BigDecimal minWithdrawal = new BigDecimal("1.00");
    private BigDecimal maxWithdrawal = new BigDecimal("100000.00");
    private BigDecimal minTransfer = new BigDecimal("1.00");
    private BigDecimal maxTransfer = new BigDecimal("250000.00");

    private int sessionTimeoutMinutes = 15;
    private int passwordMinLength = 8;
    private boolean passwordRequireSpecial = false;
    private int maxLoginAttempts = 5;

    public static SystemSettings defaults() {
        return new SystemSettings();
    }

    public static SystemSettings fromMap(Map<String, String> values) {
        SystemSettings s = defaults();
        if (values == null || values.isEmpty()) {
            return s;
        }
        s.setBankName(values.getOrDefault(KEY_BANK_NAME, s.bankName));
        s.setBankContact(values.getOrDefault(KEY_BANK_CONTACT, s.bankContact));
        s.setBankAddress(values.getOrDefault(KEY_BANK_ADDRESS, s.bankAddress));
        s.setAppName(values.getOrDefault(KEY_APP_NAME, s.appName));
        s.setAppVersion(values.getOrDefault(KEY_APP_VERSION, s.appVersion));
        s.setCurrencyDisplay(values.getOrDefault(KEY_CURRENCY_DISPLAY, s.currencyDisplay));

        s.setMinDeposit(parseDecimal(values.get(KEY_MIN_DEPOSIT), s.minDeposit));
        s.setMaxDeposit(parseDecimal(values.get(KEY_MAX_DEPOSIT), s.maxDeposit));
        s.setMinWithdrawal(parseDecimal(values.get(KEY_MIN_WITHDRAWAL), s.minWithdrawal));
        s.setMaxWithdrawal(parseDecimal(values.get(KEY_MAX_WITHDRAWAL), s.maxWithdrawal));
        s.setMinTransfer(parseDecimal(values.get(KEY_MIN_TRANSFER), s.minTransfer));
        s.setMaxTransfer(parseDecimal(values.get(KEY_MAX_TRANSFER), s.maxTransfer));

        s.setSessionTimeoutMinutes(parseInt(values.get(KEY_SESSION_TIMEOUT_MINUTES), s.sessionTimeoutMinutes));
        s.setPasswordMinLength(parseInt(values.get(KEY_PASSWORD_MIN_LENGTH), s.passwordMinLength));
        s.setPasswordRequireSpecial(Boolean.parseBoolean(values.getOrDefault(
                KEY_PASSWORD_REQUIRE_SPECIAL, String.valueOf(s.passwordRequireSpecial))));
        s.setMaxLoginAttempts(parseInt(values.get(KEY_MAX_LOGIN_ATTEMPTS), s.maxLoginAttempts));
        return s;
    }

    public Map<String, String> toMap() {
        Map<String, String> map = new LinkedHashMap<>();
        map.put(KEY_BANK_NAME, bankName);
        map.put(KEY_BANK_CONTACT, bankContact);
        map.put(KEY_BANK_ADDRESS, bankAddress);
        map.put(KEY_APP_NAME, appName);
        map.put(KEY_APP_VERSION, appVersion);
        map.put(KEY_CURRENCY_DISPLAY, currencyDisplay);
        map.put(KEY_MIN_DEPOSIT, minDeposit.toPlainString());
        map.put(KEY_MAX_DEPOSIT, maxDeposit.toPlainString());
        map.put(KEY_MIN_WITHDRAWAL, minWithdrawal.toPlainString());
        map.put(KEY_MAX_WITHDRAWAL, maxWithdrawal.toPlainString());
        map.put(KEY_MIN_TRANSFER, minTransfer.toPlainString());
        map.put(KEY_MAX_TRANSFER, maxTransfer.toPlainString());
        map.put(KEY_SESSION_TIMEOUT_MINUTES, String.valueOf(sessionTimeoutMinutes));
        map.put(KEY_PASSWORD_MIN_LENGTH, String.valueOf(passwordMinLength));
        map.put(KEY_PASSWORD_REQUIRE_SPECIAL, String.valueOf(passwordRequireSpecial));
        map.put(KEY_MAX_LOGIN_ATTEMPTS, String.valueOf(maxLoginAttempts));
        return map;
    }

    public static String categoryForKey(String key) {
        if (key != null && key.startsWith("tx.")) {
            return "TRANSACTION";
        }
        if (key != null && key.startsWith("security.")) {
            return "SECURITY";
        }
        return "GENERAL";
    }

    private static BigDecimal parseDecimal(String raw, BigDecimal fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return new BigDecimal(raw.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private static int parseInt(String raw, int fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    public String getBankName() { return bankName; }
    public void setBankName(String bankName) { this.bankName = bankName; }

    public String getBankContact() { return bankContact; }
    public void setBankContact(String bankContact) { this.bankContact = bankContact; }

    public String getBankAddress() { return bankAddress; }
    public void setBankAddress(String bankAddress) { this.bankAddress = bankAddress; }

    public String getAppName() { return appName; }
    public void setAppName(String appName) { this.appName = appName; }

    public String getAppVersion() { return appVersion; }
    public void setAppVersion(String appVersion) { this.appVersion = appVersion; }

    public String getCurrencyDisplay() { return currencyDisplay; }
    public void setCurrencyDisplay(String currencyDisplay) { this.currencyDisplay = currencyDisplay; }

    public BigDecimal getMinDeposit() { return minDeposit; }
    public void setMinDeposit(BigDecimal minDeposit) { this.minDeposit = minDeposit; }

    public BigDecimal getMaxDeposit() { return maxDeposit; }
    public void setMaxDeposit(BigDecimal maxDeposit) { this.maxDeposit = maxDeposit; }

    public BigDecimal getMinWithdrawal() { return minWithdrawal; }
    public void setMinWithdrawal(BigDecimal minWithdrawal) { this.minWithdrawal = minWithdrawal; }

    public BigDecimal getMaxWithdrawal() { return maxWithdrawal; }
    public void setMaxWithdrawal(BigDecimal maxWithdrawal) { this.maxWithdrawal = maxWithdrawal; }

    public BigDecimal getMinTransfer() { return minTransfer; }
    public void setMinTransfer(BigDecimal minTransfer) { this.minTransfer = minTransfer; }

    public BigDecimal getMaxTransfer() { return maxTransfer; }
    public void setMaxTransfer(BigDecimal maxTransfer) { this.maxTransfer = maxTransfer; }

    public int getSessionTimeoutMinutes() { return sessionTimeoutMinutes; }
    public void setSessionTimeoutMinutes(int sessionTimeoutMinutes) { this.sessionTimeoutMinutes = sessionTimeoutMinutes; }

    public int getPasswordMinLength() { return passwordMinLength; }
    public void setPasswordMinLength(int passwordMinLength) { this.passwordMinLength = passwordMinLength; }

    public boolean isPasswordRequireSpecial() { return passwordRequireSpecial; }
    public void setPasswordRequireSpecial(boolean passwordRequireSpecial) { this.passwordRequireSpecial = passwordRequireSpecial; }

    public int getMaxLoginAttempts() { return maxLoginAttempts; }
    public void setMaxLoginAttempts(int maxLoginAttempts) { this.maxLoginAttempts = maxLoginAttempts; }
}
