package com.bank.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class MoneyAndValidationTest {

    @Test
    void moneyParsingAndFormattingUsesExactBigDecimal() {
        BigDecimal parsed = MoneyUtil.parse("1,250.5");
        assertEquals(new BigDecimal("1250.50"), parsed);
        assertEquals("ETB 1,250.50", MoneyUtil.formatEtb(parsed));
    }

    @Test
    void moneyRejectsZeroNegativeAndExcessScale() {
        assertThrows(BusinessException.class, () -> MoneyUtil.requirePositive(BigDecimal.ZERO));
        assertThrows(BusinessException.class, () -> MoneyUtil.requirePositive(new BigDecimal("-10.00")));
        assertThrows(BusinessException.class, () -> MoneyUtil.parse("12.345"));
        assertThrows(BusinessException.class, () -> MoneyUtil.parse("abc"));

        BusinessException zeroEx = assertThrows(BusinessException.class, () -> MoneyUtil.parsePositive("0"));
        assertEquals("Amount must be greater than zero.", zeroEx.getMessage());
        assertThrows(BusinessException.class, () -> MoneyUtil.parsePositive("0.00"));
        assertThrows(BusinessException.class, () -> MoneyUtil.parsePositive("-50.00"));
        assertEquals(new BigDecimal("250.00"), MoneyUtil.parsePositive("250"));
    }

    @Test
    void masksAccountNumbersSafely() {
        assertEquals("********0001", MoneyUtil.maskAccountNumber("100100000001"));
    }

    @Test
    void validatesUsernamesPasswordsPhonesAndEmails() {
        assertEquals("teller1", ValidationUtil.validateUsername(" teller1 "));
        assertThrows(BusinessException.class, () -> ValidationUtil.validateUsername("ab"));
        assertDoesNotThrow(() -> ValidationUtil.validatePasswordStrength("Teller@1234"));
        assertThrows(BusinessException.class, () -> ValidationUtil.validatePasswordStrength("short1"));
        assertThrows(BusinessException.class, () -> ValidationUtil.validatePasswordStrength("onlyletters"));
        assertEquals("+251911223344", ValidationUtil.validatePhone("+251911223344"));
        assertThrows(BusinessException.class, () -> ValidationUtil.validatePhone("invalid-phone"));
        assertEquals("user@example.et", ValidationUtil.validateOptionalEmail("user@example.et"));
        assertNull(ValidationUtil.validateOptionalEmail("   "));
        assertThrows(BusinessException.class, () -> ValidationUtil.validateOptionalEmail("bad-email"));
    }

    @Test
    void passwordHashingAndVerificationWorks() {
        String hash = PasswordUtil.hashPassword("Secret@123");
        assertNotEquals("Secret@123", hash);
        assertTrue(PasswordUtil.verifyPassword("Secret@123", hash));
        assertFalse(PasswordUtil.verifyPassword("WrongPass", hash));
    }
}
