package com.bank.service;

import com.bank.model.Customer;
import com.bank.model.Role;
import com.bank.model.User;
import com.bank.model.UserStatus;
import com.bank.util.BusinessException;
import com.bank.util.PasswordUtil;
import com.bank.util.SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AuthServiceTest {

    private InMemoryBankingStore store;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        SessionManager.logout();
        store = new InMemoryBankingStore();
        authService = new AuthService(store.asUserDao(), store.asCustomerDao(), store.asAuditLogDao(), store);

        User admin = new User();
        admin.setUsername("admin1");
        admin.setPasswordHash(PasswordUtil.hashPassword("Admin@1234"));
        admin.setRole(Role.ADMIN);
        admin.setStatus(UserStatus.ACTIVE);
        store.asUserDao().create(admin);

        User inactive = new User();
        inactive.setUsername("locked1");
        inactive.setPasswordHash(PasswordUtil.hashPassword("Locked@1234"));
        inactive.setRole(Role.TELLER);
        inactive.setStatus(UserStatus.INACTIVE);
        store.asUserDao().create(inactive);
    }

    @AfterEach
    void tearDown() {
        SessionManager.logout();
    }

    @Test
    void t01LoginWithValidCredentialsCreatesSession() {
        User loggedIn = authService.login("admin1", "Admin@1234");
        assertEquals(Role.ADMIN, loggedIn.getRole());
        assertTrue(SessionManager.isAuthenticated());
        assertEquals("admin1", SessionManager.getCurrentUser().getUsername());
    }

    @Test
    void t02LoginWithWrongPasswordFailsWithoutSession() {
        assertThrows(BusinessException.class, () -> authService.login("admin1", "Wrong@999"));
        assertFalse(SessionManager.isAuthenticated());
    }

    @Test
    void t03InactiveUserLoginIsDenied() {
        assertThrows(BusinessException.class, () -> authService.login("locked1", "Locked@1234"));
        assertFalse(SessionManager.isAuthenticated());
    }

    @Test
    void customerSelfRegistrationAndPasswordChangeWork() {
        Customer cust = authService.registerCustomer(
                "cust_demo", "Cust@1234", "Hanna Alemu", "+251911555666", "hanna@demo.et", "Addis Ababa");
        assertNotNull(cust.getCustomerNumber());

        User loggedIn = authService.login("cust_demo", "Cust@1234");
        assertEquals(Role.CUSTOMER, loggedIn.getRole());
        assertEquals(cust.getId(), SessionManager.getCurrentCustomerId());

        authService.changePassword("Cust@1234", "NewCust@999");
        authService.logout();
        assertFalse(SessionManager.isAuthenticated());

        assertThrows(BusinessException.class, () -> authService.login("cust_demo", "Cust@1234"));
        assertDoesNotThrow(() -> authService.login("cust_demo", "NewCust@999"));
    }
}
