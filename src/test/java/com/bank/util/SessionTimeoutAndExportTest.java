package com.bank.util;

import com.bank.model.AccountActivityReportRow;
import com.bank.model.AccountStatus;
import com.bank.model.AccountType;
import com.bank.model.BankTransaction;
import com.bank.model.Role;
import com.bank.model.SystemSettings;
import com.bank.model.TransactionReportSummary;
import com.bank.model.TransactionStatus;
import com.bank.model.TransactionType;
import com.bank.model.User;
import com.bank.model.UserStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SessionTimeoutAndExportTest {

    @AfterEach
    void tearDown() {
        SessionManager.setClock(Clock.systemUTC());
        SessionManager.logout();
    }

    @Test
    void sessionExpiresAfterConfiguredInactivityDuration() {
        Instant t0 = Instant.parse("2026-12-18T10:00:00Z");
        MutableClock clock = new MutableClock(t0);
        SessionManager.setClock(clock);

        User user = new User(1L, "teller1", "hash", Role.TELLER, UserStatus.ACTIVE, null, null);
        SessionManager.login(user, null, 10L, 5);

        assertTrue(SessionManager.isAuthenticated());
        assertFalse(SessionManager.isSessionExpired());

        clock.advanceSeconds(299);
        assertFalse(SessionManager.isSessionExpired());
        assertDoesNotThrow(() -> SessionManager.requireAuthenticatedUser()); // touches activity

        clock.advanceSeconds(300);
        assertTrue(SessionManager.isSessionExpired());
        assertFalse(SessionManager.isAuthenticated());
        assertThrows(AuthorizationException.class, SessionManager::requireAuthenticatedUser);
    }

    @Test
    void csvAndPdfReportExportProduceValidNonEmptyFiles(@TempDir Path tempDir) throws Exception {
        SystemSettings settings = SystemSettings.defaults();
        settings.setBankName("Ethio Demo Bank");

        TransactionReportSummary summary = new TransactionReportSummary();
        summary.setStartDate(LocalDate.of(2026, 12, 1));
        summary.setEndDate(LocalDate.of(2026, 12, 18));
        summary.setTotalTransactions(3);
        summary.setSuccessfulCount(2);
        summary.setReversedCount(1);
        summary.setDepositTotal(new BigDecimal("1000.00"));
        summary.setWithdrawalTotal(new BigDecimal("250.00"));
        summary.setTransferTotal(new BigDecimal("500.00"));
        summary.setSuccessfulTotal(new BigDecimal("1750.00"));
        summary.setReversedTotal(new BigDecimal("100.00"));
        summary.setNetCashFlow(new BigDecimal("750.00"));

        AccountActivityReportRow row = new AccountActivityReportRow();
        row.setAccountNumber("100100000001");
        row.setCustomerNumber("CUST-100101");
        row.setCustomerName("Abebe Bikila");
        row.setAccountType(AccountType.SAVINGS);
        row.setStatus(AccountStatus.ACTIVE);
        row.setCurrentBalance(new BigDecimal("20000.00"));
        row.setTransactionCount(2);
        row.setPeriodVolume(new BigDecimal("1250.00"));

        BankTransaction tx = new BankTransaction();
        tx.setReferenceNumber("DEP-20261218-1001");
        tx.setTransactionType(TransactionType.DEPOSIT);
        tx.setDestinationAccountNumber("100100000001");
        tx.setAmount(new BigDecimal("1000.00"));
        tx.setStatus(TransactionStatus.SUCCESSFUL);
        tx.setPerformedByUsername("teller1");
        tx.setCreatedAt(LocalDateTime.of(2026, 12, 18, 9, 30));

        Path csvFile = tempDir.resolve("report.csv");
        Path pdfFile = tempDir.resolve("report.pdf");

        ReportExporter.exportToCsv(csvFile, settings, summary, List.of(row), List.of(tx));
        ReportExporter.exportToPdf(pdfFile, settings, summary, List.of(row), List.of(tx));

        String csvContent = Files.readString(csvFile, StandardCharsets.UTF_8);
        assertTrue(csvContent.contains("Ethio Demo Bank"));
        assertTrue(csvContent.contains("ETB 1,000.00"));
        assertTrue(csvContent.contains("Abebe Bikila"));
        assertTrue(csvContent.contains("DEP-20261218-1001"));

        byte[] pdfBytes = Files.readAllBytes(pdfFile);
        String pdfText = new String(pdfBytes, StandardCharsets.US_ASCII);
        assertTrue(pdfText.startsWith("%PDF-1.4"));
        assertTrue(pdfText.contains("Ethio Demo Bank"));
        assertTrue(pdfText.contains("%%EOF"));
    }

    private static final class MutableClock extends Clock {
        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        void advanceSeconds(long seconds) {
            this.instant = this.instant.plusSeconds(seconds);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
