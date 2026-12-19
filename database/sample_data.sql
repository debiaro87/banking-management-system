-- Banking Management System - Synthetic Demonstration Data (ETB)
-- Run AFTER schema.sql has created the banking_management_system tables.
-- All records below are strictly synthetic for academic demonstration.
--
-- Synthetic demonstration login passwords (for academic demo only):
--   admin1          -> Admin@1234
--   teller1         -> Teller@1234
--   manager1        -> Manager@1234
--   customer1       -> Cust@1234
--   customer2       -> Cust@1234
--   inactive_teller -> Teller@1234 (INACTIVE status - login blocked)

USE banking_management_system;

INSERT INTO users (id, username, password_hash, role, status) VALUES
    (1, 'admin1', '$2a$10$h1.hS6j.8cQ6ulFpqwfMve3pftDMTSDm1otEzaJhJqHh1vghKQILO', 'ADMIN', 'ACTIVE'),
    (2, 'teller1', '$2a$10$3LSJlNLWDqeraY7NANpeX.aqOSnfQDm5hbfXTvJFSz0KREVcoRgiq', 'TELLER', 'ACTIVE'),
    (3, 'manager1', '$2a$10$JOQ67T2vk2ezCoZ.S0YaVO6KC/YWMTtVN4orRy.gHvItXGbVZ83Ea', 'MANAGER', 'ACTIVE'),
    (4, 'customer1', '$2a$10$X7Rv6ldcE0ZN5EzBBX3Oi.1gHutKUvUa5woe0jpL7/hR7NqPcpcKq', 'CUSTOMER', 'ACTIVE'),
    (5, 'customer2', '$2a$10$X7Rv6ldcE0ZN5EzBBX3Oi.1gHutKUvUa5woe0jpL7/hR7NqPcpcKq', 'CUSTOMER', 'ACTIVE'),
    (6, 'inactive_teller', '$2a$10$3LSJlNLWDqeraY7NANpeX.aqOSnfQDm5hbfXTvJFSz0KREVcoRgiq', 'TELLER', 'INACTIVE');

INSERT INTO customers (id, user_id, customer_number, full_name, phone, email, address, status) VALUES
    (1, 4, 'CUST-100101', 'Abebe Bikila', '+251911000101', 'abebe.demo@example.et', 'Bole Sub-City, Addis Ababa', 'ACTIVE'),
    (2, 5, 'CUST-100102', 'Tigist Lemma', '+251911000102', 'tigist.demo@example.et', 'Yeka Sub-City, Addis Ababa', 'ACTIVE'),
    (3, NULL, 'CUST-100103', 'Dawit Tesfaye', '+251911000103', 'dawit.demo@example.et', 'Kirkos Sub-City, Addis Ababa', 'ACTIVE');

-- Account balances reconcile exactly with the sample transactions below:
--   100100000001 (Abebe Savings): +25000.00 - 3000.00 - 2000.00 = 20000.00 ETB
--   200100000002 (Abebe Current): +10000.00                      = 10000.00 ETB
--   100100000003 (Tigist Savings): +15000.00 + 3000.00           = 18000.00 ETB
--   100100000004 (Dawit Savings - SUSPENDED): +5000.00           =  5000.00 ETB
INSERT INTO accounts (id, customer_id, account_number, account_type, balance, status) VALUES
    (1, 1, '100100000001', 'SAVINGS', 20000.00, 'ACTIVE'),
    (2, 1, '200100000002', 'CURRENT', 10000.00, 'ACTIVE'),
    (3, 2, '100100000003', 'SAVINGS', 18000.00, 'ACTIVE'),
    (4, 3, '100100000004', 'SAVINGS', 5000.00, 'SUSPENDED');

INSERT INTO transactions (id, reference_number, transaction_type, source_account_id, destination_account_id, amount, status, description, performed_by, reversal_of_transaction_id) VALUES
    (1, 'DEP-20261218090001-1001', 'DEPOSIT', NULL, 1, 25000.00, 'SUCCESSFUL', 'Opening deposit', 2, NULL),
    (2, 'DEP-20261218090500-1002', 'DEPOSIT', NULL, 2, 10000.00, 'SUCCESSFUL', 'Opening deposit', 2, NULL),
    (3, 'DEP-20261218091000-1003', 'DEPOSIT', NULL, 3, 15000.00, 'SUCCESSFUL', 'Opening deposit', 2, NULL),
    (4, 'DEP-20261218091500-1004', 'DEPOSIT', NULL, 4, 5000.00, 'SUCCESSFUL', 'Opening deposit', 2, NULL),
    (5, 'TRF-20261218100000-2001', 'TRANSFER', 1, 3, 3000.00, 'SUCCESSFUL', 'Monthly rent transfer', 2, NULL),
    (6, 'WDR-20261218103000-3001', 'WITHDRAWAL', 1, NULL, 2000.00, 'SUCCESSFUL', 'Counter cash withdrawal', 2, NULL);

INSERT INTO audit_logs (user_id, action, entity_type, entity_id, details) VALUES
    (1, 'SYSTEM_SEEDED', 'USER', 1, 'Initialized synthetic academic demonstration records'),
    (2, 'TRANSFER_COMPLETED', 'TRANSACTION', 5, 'Transferred ETB 3,000.00 from ********0001 to ********0003');

INSERT IGNORE INTO system_settings (setting_key, setting_value, category, description) VALUES
    ('bank.name', 'Banking Management System', 'GENERAL', 'Display name of the bank'),
    ('bank.contact', '+251-11-000-0000 | support@bms-demo.et', 'GENERAL', 'Bank contact phone and email'),
    ('bank.address', 'Addis Ababa, Ethiopia', 'GENERAL', 'Headquarters address'),
    ('app.name', 'Banking Management System', 'GENERAL', 'Application display title'),
    ('app.version', '1.1.0', 'GENERAL', 'Application release version'),
    ('currency.display', 'ETB', 'GENERAL', 'Display currency code'),
    ('tx.min_deposit', '1.00', 'TRANSACTION', 'Minimum deposit amount in ETB'),
    ('tx.max_deposit', '500000.00', 'TRANSACTION', 'Maximum single deposit amount in ETB'),
    ('tx.min_withdrawal', '1.00', 'TRANSACTION', 'Minimum withdrawal amount in ETB'),
    ('tx.max_withdrawal', '100000.00', 'TRANSACTION', 'Maximum single withdrawal amount in ETB'),
    ('tx.min_transfer', '1.00', 'TRANSACTION', 'Minimum transfer amount in ETB'),
    ('tx.max_transfer', '250000.00', 'TRANSACTION', 'Maximum single transfer amount in ETB'),
    ('security.session_timeout_minutes', '15', 'SECURITY', 'Inactivity session timeout in minutes'),
    ('security.password_min_length', '8', 'SECURITY', 'Minimum password length'),
    ('security.password_require_special', 'false', 'SECURITY', 'Require special character in password'),
    ('security.max_login_attempts', '5', 'SECURITY', 'Maximum failed login attempts before lockout');
