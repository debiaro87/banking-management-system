package com.bank.service;

import com.bank.dao.AuditLogDao;
import com.bank.dao.CustomerDao;
import com.bank.dao.JdbcAuditLogDao;
import com.bank.dao.JdbcCustomerDao;
import com.bank.dao.JdbcSystemSettingsDao;
import com.bank.dao.JdbcTransactionRunner;
import com.bank.dao.JdbcUserDao;
import com.bank.dao.TransactionRunner;
import com.bank.dao.UserDao;
import com.bank.model.AuditLog;
import com.bank.model.Customer;
import com.bank.model.CustomerStatus;
import com.bank.model.Role;
import com.bank.model.SystemSettings;
import com.bank.model.User;
import com.bank.model.UserStatus;
import com.bank.util.AuthorizationException;
import com.bank.util.BusinessException;
import com.bank.util.PasswordUtil;
import com.bank.util.ReferenceGenerator;
import com.bank.util.SessionManager;
import com.bank.util.ValidationUtil;

import java.util.List;
import java.util.Optional;

/**
 * Service for customer profile registration, lookup, updates, and strict customer data isolation.
 */
public class CustomerService {

    private final CustomerDao customerDao;
    private final UserDao userDao;
    private final AuditLogDao auditLogDao;
    private final TransactionRunner transactionRunner;
    private final SystemSettingsService settingsService;

    public CustomerService() {
        this(new JdbcCustomerDao(), new JdbcUserDao(), new JdbcAuditLogDao(), new JdbcTransactionRunner(),
                new SystemSettingsService(new JdbcSystemSettingsDao(), new JdbcAuditLogDao()));
    }

    public CustomerService(CustomerDao customerDao, UserDao userDao, AuditLogDao auditLogDao,
                           TransactionRunner transactionRunner) {
        this(customerDao, userDao, auditLogDao, transactionRunner,
                new SystemSettingsService(new JdbcSystemSettingsDao(), auditLogDao));
    }

    public CustomerService(CustomerDao customerDao, UserDao userDao, AuditLogDao auditLogDao,
                           TransactionRunner transactionRunner, SystemSettingsService settingsService) {
        this.customerDao = customerDao;
        this.userDao = userDao;
        this.auditLogDao = auditLogDao;
        this.transactionRunner = transactionRunner;
        this.settingsService = settingsService;
    }

    /**
     * Registers a new customer (with optional portal login credentials).
     * Permitted for ADMIN and TELLER only.
     */
    public Customer createCustomer(String fullName, String phone, String email, String address,
                                   String portalUsername, String portalPassword) {
        User actor = SessionManager.requireRole(Role.ADMIN, Role.TELLER);

        String validName = ValidationUtil.validateFullName(fullName);
        String validPhone = ValidationUtil.validatePhone(phone);
        String validEmail = ValidationUtil.validateOptionalEmail(email);
        String validAddress = ValidationUtil.validateAddress(address);

        if (customerDao.findByPhone(validPhone).isPresent()) {
            throw new BusinessException("A customer with phone number '" + validPhone + "' already exists.");
        }
        if (validEmail != null && customerDao.findByEmail(validEmail).isPresent()) {
            throw new BusinessException("A customer with email '" + validEmail + "' already exists.");
        }

        boolean createLogin = portalUsername != null && !portalUsername.trim().isEmpty();
        String validUsername = null;
        if (createLogin) {
            validUsername = ValidationUtil.validateUsername(portalUsername);
            SystemSettings settings = settingsService.getSettings();
            ValidationUtil.validatePasswordStrength(portalPassword,
                    settings.getPasswordMinLength(), settings.isPasswordRequireSpecial());
            if (userDao.findByUsername(validUsername).isPresent()) {
                throw new BusinessException("Username '" + validUsername + "' is already taken.");
            }
        } else if (portalPassword != null && !portalPassword.isEmpty()) {
            throw new BusinessException("Provide a portal username together with the password, or leave both blank.");
        }

        final String finalUsername = validUsername;
        return transactionRunner.runInTransaction(ctx -> {
            Long userId = null;
            if (finalUsername != null) {
                User portalUser = new User();
                portalUser.setUsername(finalUsername);
                portalUser.setPasswordHash(PasswordUtil.hashPassword(portalPassword));
                portalUser.setRole(Role.CUSTOMER);
                portalUser.setStatus(UserStatus.ACTIVE);
                userId = userDao.create(portalUser, ctx).getId();
            }

            Customer customer = new Customer();
            customer.setUserId(userId);
            customer.setCustomerNumber(generateUniqueCustomerNumber());
            customer.setFullName(validName);
            customer.setPhone(validPhone);
            customer.setEmail(validEmail);
            customer.setAddress(validAddress);
            customer.setStatus(CustomerStatus.ACTIVE);
            Customer created = customerDao.create(customer, ctx);

            auditLogDao.create(new AuditLog(actor.getId(), "CUSTOMER_CREATED", "CUSTOMER", created.getId(),
                    "Registered customer " + created.getCustomerNumber() + " (" + created.getFullName() + ")"), ctx);
            return created;
        });
    }

    /**
     * Updates customer profile details (ADMIN or TELLER). Only ADMIN may change customer status.
     */
    public void updateCustomer(long customerId, String fullName, String phone, String email,
                               String address, CustomerStatus newStatus) {
        User actor = SessionManager.requireRole(Role.ADMIN, Role.TELLER);

        Customer existing = customerDao.findById(customerId)
                .orElseThrow(() -> new BusinessException("Customer record not found."));

        String validName = ValidationUtil.validateFullName(fullName);
        String validPhone = ValidationUtil.validatePhone(phone);
        String validEmail = ValidationUtil.validateOptionalEmail(email);
        String validAddress = ValidationUtil.validateAddress(address);

        Optional<Customer> byPhone = customerDao.findByPhone(validPhone);
        if (byPhone.isPresent() && byPhone.get().getId() != customerId) {
            throw new BusinessException("Another customer already uses this phone number.");
        }
        if (validEmail != null) {
            Optional<Customer> byEmail = customerDao.findByEmail(validEmail);
            if (byEmail.isPresent() && byEmail.get().getId() != customerId) {
                throw new BusinessException("Another customer already uses this email address.");
            }
        }

        if (newStatus != null && newStatus != existing.getStatus() && actor.getRole() != Role.ADMIN) {
            throw new AuthorizationException("Only administrators can change customer active/inactive status.");
        }

        existing.setFullName(validName);
        existing.setPhone(validPhone);
        existing.setEmail(validEmail);
        existing.setAddress(validAddress);
        if (newStatus != null && actor.getRole() == Role.ADMIN) {
            existing.setStatus(newStatus);
        }

        customerDao.update(existing);
        auditLogDao.create(new AuditLog(actor.getId(), "CUSTOMER_UPDATED", "CUSTOMER", customerId,
                "Updated customer profile " + existing.getCustomerNumber()));
    }

    /**
     * Allows an authenticated CUSTOMER to update only their own permitted contact details.
     */
    public Customer updateOwnProfile(String phone, String email, String address) {
        User actor = SessionManager.requireRole(Role.CUSTOMER);
        Long ownCustomerId = SessionManager.getCurrentCustomerId();
        if (ownCustomerId == null) {
            throw new AuthorizationException("No customer profile linked to current session.");
        }

        Customer existing = customerDao.findById(ownCustomerId)
                .orElseThrow(() -> new BusinessException("Customer profile not found."));

        String validPhone = ValidationUtil.validatePhone(phone);
        String validEmail = ValidationUtil.validateOptionalEmail(email);
        String validAddress = ValidationUtil.validateAddress(address);

        Optional<Customer> byPhone = customerDao.findByPhone(validPhone);
        if (byPhone.isPresent() && byPhone.get().getId() != ownCustomerId) {
            throw new BusinessException("Phone number is already registered to another profile.");
        }
        if (validEmail != null) {
            Optional<Customer> byEmail = customerDao.findByEmail(validEmail);
            if (byEmail.isPresent() && byEmail.get().getId() != ownCustomerId) {
                throw new BusinessException("Email is already registered to another profile.");
            }
        }

        existing.setPhone(validPhone);
        existing.setEmail(validEmail);
        existing.setAddress(validAddress);
        customerDao.update(existing);

        auditLogDao.create(new AuditLog(actor.getId(), "CUSTOMER_SELF_UPDATED", "CUSTOMER", ownCustomerId,
                "Customer updated own contact information"));
        return existing;
    }

    /**
     * Searches all customers (staff roles only: ADMIN, TELLER, MANAGER).
     */
    public List<Customer> searchCustomers(String keyword) {
        SessionManager.requireRole(Role.ADMIN, Role.TELLER, Role.MANAGER);
        return customerDao.search(keyword);
    }

    /**
     * Fetches a customer record, enforcing customer data isolation.
     */
    public Customer getCustomerById(long customerId) {
        User actor = SessionManager.requireAuthenticatedUser();
        if (actor.getRole() == Role.CUSTOMER) {
            Long ownId = SessionManager.getCurrentCustomerId();
            if (ownId == null || ownId != customerId) {
                throw new AuthorizationException("Customers may only access their own profile.");
            }
        }
        return customerDao.findById(customerId)
                .orElseThrow(() -> new BusinessException("Customer not found."));
    }

    /**
     * Returns the logged-in customer's own profile.
     */
    public Customer getOwnProfile() {
        SessionManager.requireRole(Role.CUSTOMER);
        Long ownId = SessionManager.getCurrentCustomerId();
        if (ownId == null) {
            throw new AuthorizationException("No customer profile linked to current session.");
        }
        return customerDao.findById(ownId)
                .orElseThrow(() -> new BusinessException("Customer profile not found."));
    }

    public long countAllCustomers() {
        SessionManager.requireRole(Role.ADMIN, Role.MANAGER, Role.TELLER);
        return customerDao.countAll();
    }

    public long countActiveCustomers() {
        SessionManager.requireRole(Role.ADMIN, Role.MANAGER, Role.TELLER);
        return customerDao.countActive();
    }

    private String generateUniqueCustomerNumber() {
        for (int i = 0; i < 10; i++) {
            String candidate = ReferenceGenerator.generateCustomerNumber();
            if (customerDao.findByCustomerNumber(candidate).isEmpty()) {
                return candidate;
            }
        }
        throw new BusinessException("Could not generate a unique customer number.");
    }
}
