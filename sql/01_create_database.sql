-- Run once as the MySQL root user. Tables are added in Phase 2.
CREATE DATABASE IF NOT EXISTS banking_management_system
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- A dedicated user, so the application never uses root.
-- Change the password here AND in config/database.properties.
CREATE USER IF NOT EXISTS 'bank_app'@'localhost' IDENTIFIED BY 'ChangeMe_123';
GRANT SELECT, INSERT, UPDATE, DELETE ON banking_management_system.* TO 'bank_app'@'localhost';
