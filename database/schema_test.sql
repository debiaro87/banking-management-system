-- Banking Management System - Isolated Test Database Schema (MySQL 8.0+)
-- Used exclusively by automated integration tests so main data is never touched.

CREATE DATABASE IF NOT EXISTS banking_management_system_test
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE banking_management_system_test;

CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role ENUM('ADMIN', 'CUSTOMER', 'TELLER', 'MANAGER') NOT NULL,
    status ENUM('ACTIVE', 'INACTIVE') NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uq_test_users_username UNIQUE (username)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS customers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NULL,
    customer_number VARCHAR(30) NOT NULL,
    full_name VARCHAR(120) NOT NULL,
    phone VARCHAR(25) NOT NULL,
    email VARCHAR(120) NULL,
    address VARCHAR(255) NOT NULL,
    status ENUM('ACTIVE', 'INACTIVE') NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uq_test_customers_user_id UNIQUE (user_id),
    CONSTRAINT uq_test_customers_number UNIQUE (customer_number),
    CONSTRAINT uq_test_customers_phone UNIQUE (phone),
    CONSTRAINT uq_test_customers_email UNIQUE (email),
    CONSTRAINT fk_test_customers_user FOREIGN KEY (user_id) REFERENCES users (id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB;

CREATE INDEX idx_test_customers_full_name ON customers (full_name);
CREATE INDEX idx_test_customers_status ON customers (status);

CREATE TABLE IF NOT EXISTS accounts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    account_number VARCHAR(30) NOT NULL,
    account_type ENUM('SAVINGS', 'CURRENT') NOT NULL,
    balance DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    status ENUM('ACTIVE', 'INACTIVE', 'SUSPENDED', 'CLOSED') NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uq_test_accounts_number UNIQUE (account_number),
    CONSTRAINT fk_test_accounts_customer FOREIGN KEY (customer_id) REFERENCES customers (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT chk_test_accounts_balance_non_negative CHECK (balance >= 0.00)
) ENGINE=InnoDB;

CREATE INDEX idx_test_accounts_customer_id ON accounts (customer_id);
CREATE INDEX idx_test_accounts_status ON accounts (status);

CREATE TABLE IF NOT EXISTS transactions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    reference_number VARCHAR(40) NOT NULL,
    transaction_type ENUM('DEPOSIT', 'WITHDRAWAL', 'TRANSFER') NOT NULL,
    source_account_id BIGINT NULL,
    destination_account_id BIGINT NULL,
    amount DECIMAL(15, 2) NOT NULL,
    status ENUM('SUCCESSFUL', 'FAILED', 'REVERSED') NOT NULL DEFAULT 'SUCCESSFUL',
    description VARCHAR(255) NULL,
    performed_by BIGINT NOT NULL,
    reversal_of_transaction_id BIGINT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_test_transactions_reference UNIQUE (reference_number),
    CONSTRAINT uq_test_transactions_reversal_of UNIQUE (reversal_of_transaction_id),
    CONSTRAINT fk_test_transactions_source_account FOREIGN KEY (source_account_id) REFERENCES accounts (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_test_transactions_dest_account FOREIGN KEY (destination_account_id) REFERENCES accounts (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_test_transactions_performed_by FOREIGN KEY (performed_by) REFERENCES users (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_test_transactions_reversal_of FOREIGN KEY (reversal_of_transaction_id) REFERENCES transactions (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT chk_test_transactions_amount_positive CHECK (amount > 0.00)
) ENGINE=InnoDB;

CREATE INDEX idx_test_transactions_created_at ON transactions (created_at);
CREATE INDEX idx_test_transactions_type_status ON transactions (transaction_type, status);
CREATE INDEX idx_test_transactions_source_account ON transactions (source_account_id);
CREATE INDEX idx_test_transactions_dest_account ON transactions (destination_account_id);
CREATE INDEX idx_test_transactions_performed_by ON transactions (performed_by);

CREATE TABLE IF NOT EXISTS audit_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NULL,
    action VARCHAR(80) NOT NULL,
    entity_type VARCHAR(50) NOT NULL,
    entity_id BIGINT NULL,
    details TEXT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_test_audit_logs_user FOREIGN KEY (user_id) REFERENCES users (id)
        ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB;

CREATE INDEX idx_test_audit_logs_user_id ON audit_logs (user_id);
CREATE INDEX idx_test_audit_logs_entity ON audit_logs (entity_type, entity_id);
CREATE INDEX idx_test_audit_logs_created_at ON audit_logs (created_at);

CREATE TABLE IF NOT EXISTS system_settings (
    setting_key VARCHAR(80) PRIMARY KEY,
    setting_value VARCHAR(500) NOT NULL,
    category ENUM('GENERAL', 'TRANSACTION', 'SECURITY') NOT NULL,
    description VARCHAR(255) NULL,
    updated_by BIGINT NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_test_system_settings_user FOREIGN KEY (updated_by) REFERENCES users (id)
        ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS login_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NULL,
    username VARCHAR(50) NOT NULL,
    auth_method ENUM('PASSWORD', 'SECURE_ID_DEMO') NOT NULL DEFAULT 'PASSWORD',
    login_result ENUM('SUCCESS', 'FAILED', 'BLOCKED') NOT NULL,
    failure_reason VARCHAR(255) NULL,
    login_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    logout_at TIMESTAMP NULL,
    logout_reason VARCHAR(50) NULL,
    CONSTRAINT fk_test_login_history_user FOREIGN KEY (user_id) REFERENCES users (id)
        ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB;

CREATE INDEX idx_test_login_history_user_id ON login_history (user_id);
CREATE INDEX idx_test_login_history_username ON login_history (username);
CREATE INDEX idx_test_login_history_login_at ON login_history (login_at);
CREATE INDEX idx_test_login_history_result ON login_history (login_result);

CREATE TABLE IF NOT EXISTS notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(120) NOT NULL,
    message TEXT NOT NULL,
    category VARCHAR(40) NOT NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    related_entity_type VARCHAR(50) NULL,
    related_entity_id BIGINT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    read_at TIMESTAMP NULL,
    CONSTRAINT fk_test_notifications_user FOREIGN KEY (user_id) REFERENCES users (id)
        ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB;

CREATE INDEX idx_test_notifications_user_read ON notifications (user_id, is_read);
CREATE INDEX idx_test_notifications_created_at ON notifications (created_at);

CREATE TABLE IF NOT EXISTS backup_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    file_name VARCHAR(160) NOT NULL,
    file_path VARCHAR(400) NOT NULL,
    backup_type ENUM('MANUAL', 'PRE_RESTORE', 'RESTORE') NOT NULL,
    status ENUM('SUCCESS', 'FAILED') NOT NULL,
    checksum VARCHAR(64) NULL,
    details VARCHAR(500) NULL,
    performed_by BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_test_backup_history_user FOREIGN KEY (performed_by) REFERENCES users (id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB;

CREATE INDEX idx_test_backup_history_created_at ON backup_history (created_at);

CREATE TABLE IF NOT EXISTS biometric_enrollments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    template_token_hash VARCHAR(100) NOT NULL,
    enrolled_label VARCHAR(80) NOT NULL,
    status ENUM('ACTIVE', 'DISABLED') NOT NULL DEFAULT 'ACTIVE',
    enrolled_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uq_test_biometric_user UNIQUE (user_id),
    CONSTRAINT fk_test_biometric_user FOREIGN KEY (user_id) REFERENCES users (id)
        ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB;
