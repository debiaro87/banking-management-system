-- Run once as the MySQL root user, after 01_create_database.sql. Safe to run again.
USE banking_management_system;

-- Login details. Every person who can sign in has one row here.
CREATE TABLE IF NOT EXISTS users (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL,
    email         VARCHAR(100) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role          VARCHAR(10)  NOT NULL,
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_users_username UNIQUE (username),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT ck_users_role CHECK (role IN ('ADMIN', 'CUSTOMER'))
);

-- Personal details of a customer. Administrators have no row here.
CREATE TABLE IF NOT EXISTS customers (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT       NOT NULL,
    full_name  VARCHAR(100) NOT NULL,
    phone      VARCHAR(20)  NOT NULL,
    address    VARCHAR(200) NOT NULL,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_customers_user UNIQUE (user_id),
    CONSTRAINT uq_customers_phone UNIQUE (phone),
    CONSTRAINT fk_customers_user FOREIGN KEY (user_id) REFERENCES users (id),
    INDEX ix_customers_name (full_name)
);

-- One savings account per customer.
CREATE TABLE IF NOT EXISTS accounts (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id    BIGINT        NOT NULL,
    account_number VARCHAR(20)   NOT NULL,
    balance        DECIMAL(15,2) NOT NULL DEFAULT 0.00,
    account_type   VARCHAR(10)   NOT NULL DEFAULT 'SAVINGS',
    status         VARCHAR(10)   NOT NULL DEFAULT 'ACTIVE',
    created_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_accounts_customer UNIQUE (customer_id),
    CONSTRAINT uq_accounts_number UNIQUE (account_number),
    CONSTRAINT fk_accounts_customer FOREIGN KEY (customer_id) REFERENCES customers (id),
    CONSTRAINT ck_accounts_balance CHECK (balance >= 0),
    CONSTRAINT ck_accounts_type CHECK (account_type = 'SAVINGS'),
    CONSTRAINT ck_accounts_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

-- Every movement of money.
CREATE TABLE IF NOT EXISTS transactions (
    id                     BIGINT AUTO_INCREMENT PRIMARY KEY,
    transaction_reference  VARCHAR(40)   NOT NULL,
    transaction_type       VARCHAR(10)   NOT NULL,
    source_account_id      BIGINT        NULL,
    destination_account_id BIGINT        NULL,
    amount                 DECIMAL(15,2) NOT NULL,
    description            VARCHAR(200)  NULL,
    transaction_date       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status                 VARCHAR(10)   NOT NULL DEFAULT 'SUCCESS',
    CONSTRAINT uq_transactions_reference UNIQUE (transaction_reference),
    CONSTRAINT fk_transactions_source FOREIGN KEY (source_account_id) REFERENCES accounts (id),
    CONSTRAINT fk_transactions_destination FOREIGN KEY (destination_account_id) REFERENCES accounts (id),
    CONSTRAINT ck_transactions_amount CHECK (amount > 0),
    CONSTRAINT ck_transactions_status CHECK (status IN ('SUCCESS', 'FAILED')),
    -- Which accounts must be filled in depends on the type.
    CONSTRAINT ck_transactions_accounts CHECK (
        (transaction_type = 'DEPOSIT'
            AND source_account_id IS NULL AND destination_account_id IS NOT NULL)
        OR (transaction_type = 'WITHDRAWAL'
            AND source_account_id IS NOT NULL AND destination_account_id IS NULL)
        OR (transaction_type = 'TRANSFER'
            AND source_account_id IS NOT NULL AND destination_account_id IS NOT NULL
            AND source_account_id <> destination_account_id)
    ),
    INDEX ix_transactions_date (transaction_date)
);
