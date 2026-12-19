-- Banking Management System - Non-Destructive Enhancement Migration (v1.1.0)
-- Safely adds new enhancement tables to existing banking_management_system and banking_management_system_test
-- without modifying or deleting any existing users, customers, accounts, transactions, or audit_logs.

USE banking_management_system;

CREATE TABLE IF NOT EXISTS system_settings (
    setting_key VARCHAR(80) PRIMARY KEY,
    setting_value VARCHAR(500) NOT NULL,
    category ENUM('GENERAL', 'TRANSACTION', 'SECURITY') NOT NULL,
    description VARCHAR(255) NULL,
    updated_by BIGINT NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_system_settings_user FOREIGN KEY (updated_by) REFERENCES users (id)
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
    CONSTRAINT fk_login_history_user FOREIGN KEY (user_id) REFERENCES users (id)
        ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB;

CREATE INDEX idx_login_history_user_id ON login_history (user_id);
CREATE INDEX idx_login_history_username ON login_history (username);
CREATE INDEX idx_login_history_login_at ON login_history (login_at);
CREATE INDEX idx_login_history_result ON login_history (login_result);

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
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users (id)
        ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB;

CREATE INDEX idx_notifications_user_read ON notifications (user_id, is_read);
CREATE INDEX idx_notifications_created_at ON notifications (created_at);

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
    CONSTRAINT fk_backup_history_user FOREIGN KEY (performed_by) REFERENCES users (id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB;

CREATE INDEX idx_backup_history_created_at ON backup_history (created_at);

CREATE TABLE IF NOT EXISTS biometric_enrollments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    template_token_hash VARCHAR(100) NOT NULL,
    enrolled_label VARCHAR(80) NOT NULL,
    status ENUM('ACTIVE', 'DISABLED') NOT NULL DEFAULT 'ACTIVE',
    enrolled_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uq_biometric_user UNIQUE (user_id),
    CONSTRAINT fk_biometric_user FOREIGN KEY (user_id) REFERENCES users (id)
        ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB;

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

USE banking_management_system_test;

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
