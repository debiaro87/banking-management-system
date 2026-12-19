# Architecture, Database Design & Security Guide (v1.1.0)

## 1. Layered Architecture

The system follows a strict layered architecture under `com.bank` so UI code never runs SQL and persistence code never manipulates JavaFX controls:

```mermaid
flowchart TD
    UI["JavaFX FXML Views + CSS"] --> CTRL["controller/ (Login, 4 Role Dashboards, FeatureDialogs, SceneNavigator)"]
    CTRL --> SVC["service/ (Validation, RBAC, Settings, Transactions, Reports, Notifications, Backup, SecureID)"]
    SVC --> DAO["dao/ (Interfaces + JDBC PreparedStatement + Row Locking)"]
    DAO --> DB[("MySQL 8: banking_management_system")]
    SVC -.-> UTIL["util/ (PasswordUtil, MoneyUtil, SessionManager, ValidationUtil, ReportExporter)"]
    DAO -.-> CFG["config/ (DatabaseConfig, DatabaseConnection)"]
```

### Package Explanations (for Academic Viva)
- **`com.bank.launcher`**: `Launcher` separates the static `main` entry point from `MainApp` (which extends `Application`) so JavaFX starts reliably across IDEs and packaged JARs.
- **`com.bank.model`**: Domain entities (`User`, `Customer`, `Account`, `BankTransaction`, `AuditLog`, `TransactionReportSummary`, `AccountActivityReportRow`, `SystemSettings`, `LoginHistoryEntry`, `Notification`, `BackupRecord`, `BackupValidationResult`, `BiometricEnrollment`) and enums (`Role`, `AccountType`, `AccountStatus`, `TransactionType`, `TransactionStatus`, `AuthMethod`, `LoginResult`, `BackupType`, `BackupStatus`, `BiometricStatus`).
- **`com.bank.dao`**: Persistence interfaces and JDBC implementations (`JdbcUserDao`, `JdbcCustomerDao`, `JdbcAccountDao`, `JdbcTransactionDao`, `JdbcAuditLogDao`, `JdbcSystemSettingsDao`, `JdbcLoginHistoryDao`, `JdbcNotificationDao`, `JdbcBackupDao`, `JdbcBiometricEnrollmentDao`, `JdbcTransactionRunner`). Separating interfaces from JDBC classes lets unit/service tests run cleanly in memory while production queries remain parameterized.
- **`com.bank.service`**: Business rules, service-layer permission checks (`SessionManager.requireRole(...)`), configurable limits/policies (`SystemSettingsService`), atomic transaction boundaries (`TransactionRunner.runInTransaction(...)`), notifications (`NotificationService`), backup/recovery (`BackupService`), and simulated biometrics (`SecureIdService` + `BiometricVerifier`).
- **`com.bank.controller`**: JavaFX FXML controllers (`LoginController`, `AdminDashboardController`, `TellerDashboardController`, `CustomerDashboardController`, `ManagerDashboardController`), `SceneNavigator` (including inactivity timeout monitoring), `FeatureDialogs` (Notification Center + BMS SecureID dialogs), `StaffAccountDialogs`, `TableFormatUtil`, and `UiUtil`.
- **`com.bank.util` & `com.bank.config`**: `PasswordUtil` (BCrypt), `MoneyUtil` (`BigDecimal` ETB arithmetic), `ValidationUtil`, `SessionManager`, `ReportExporter` (CSV & multi-page PDF 1.4 writer), `AppLogger`, `DatabaseConfig`, and `DatabaseConnection`.

---

## 2. Database Entity-Relationship Design (10 Core Tables)

```mermaid
erDiagram
    users ||--o| customers : "optional 1-to-1 login"
    users ||--o| biometric_enrollments : "optional SecureID sim"
    users ||--o{ login_history : "auth & logout events"
    users ||--o{ notifications : "user-scoped alerts"
    users ||--o{ backup_history : "performed_by"
    users ||--o{ system_settings : "updated_by"
    users ||--o{ audit_logs : "user_id"
    customers ||--o{ accounts : "owns 0..*"
    accounts ||--o{ transactions : "source_account_id"
    accounts ||--o{ transactions : "destination_account_id"
    users ||--o{ transactions : "performed_by"
    transactions ||--o| transactions : "reversal_of_transaction_id"
```

### Key Integrity Controls
- `customers.user_id` is `NULL`able and `UNIQUE`: staff (`ADMIN`, `TELLER`, `MANAGER`) do not require customer profiles, walk-in customers can exist without portal logins, and portal customers map 1-to-1 to their `customers` row.
- `accounts.balance` and `transactions.amount` use `DECIMAL(15,2)` mapped strictly to Java `BigDecimal` (scale 2, `RoundingMode.HALF_UP`).
- `accounts` enforces `CHECK (balance >= 0.00)` and `transactions` enforces `CHECK (amount > 0.00)`.
- `transactions.reversal_of_transaction_id` has a `UNIQUE` foreign key to `transactions.id`, preventing duplicate reversals at both service and database levels.
- `biometric_enrollments.user_id` is `UNIQUE`, preventing duplicate active simulated enrollments.

---

## 3. Atomic Transfer & Post-Commit Notification Flow

```mermaid
sequenceDiagram
    actor Teller
    participant UI as TellerDashboardController
    participant SVC as TransactionService
    participant RUN as JdbcTransactionRunner
    participant DAO as AccountDao & TransactionDao
    participant NOTIF as NotificationService
    participant DB as MySQL 8

    Teller->>UI: Enter source, destination, amount (ETB) & confirm
    UI->>SVC: transfer(src, dest, amount, desc)
    SVC->>SVC: requireRole(TELLER), validate amount > 0, limits, src != dest
    SVC->>RUN: runInTransaction(...)
    RUN->>DB: setAutoCommit(false)
    SVC->>DAO: findByIdForUpdate(minId) & findByIdForUpdate(maxId)
    DAO->>DB: SELECT ... FOR UPDATE (deterministic order prevents deadlocks)
    SVC->>SVC: Verify both ACTIVE and source balance >= amount
    SVC->>DAO: updateBalance(source), updateBalance(dest), create(tx), create(auditLog)
    alt All operations succeed
        RUN->>DB: commit()
        SVC->>NOTIF: Notify source & destination portal customers
        SVC-->>UI: Return BankTransaction -> show Receipt (both owner names)
    else Any validation or DB error occurs
        RUN->>DB: rollback()
        SVC-->>UI: Throw friendly error; balances unchanged & no notification sent
    end
```

---

## 4. Role-Based Authorization Matrix (Enforced in Service Layer)

| Capability | ADMIN | TELLER | CUSTOMER | MANAGER |
|---|:---:|:---:|:---:|:---:|
| Login (Password / SecureID Demo) / Logout / Change Password | Yes | Yes | Yes | Yes |
| Enroll / Disable Own BMS SecureID (Demo) | Yes | Yes | Yes | Yes |
| View / Mark Own Notifications Read | Yes | Yes | Yes | Yes |
| Broadcast Announcements | Yes | No | No | No |
| Manage System Settings (General / Limits / Security) | Yes | No | No | No |
| View Login & Session History | Yes | No | No | No |
| Create / Validate / Restore Database Backups | Yes | No | No | No |
| Create / Update / Reset Staff Users | Yes | No | No | No |
| Register Customer / Edit Customer Details | Yes | Yes | Own Contact Only | No |
| Change Customer Active/Inactive Status | Yes | No | No | No |
| Open Savings / Current Account | Yes | Yes | No | No |
| Change Account Status (`ACTIVE`/`SUSPENDED`/`CLOSED`) | Yes | No | No | No |
| Deposit / Withdrawal / Transfer | No | Yes | No | No |
| Reverse Eligible Transaction | Yes | Yes | No | No |
| View Transactions / Receipts | All | All | Own Accounts Only | All (Read-Only) |
| Daily / Weekly / Monthly / Account Activity Reports + CSV/PDF Export | Overview/Admin | No | No | Yes |
| View Audit Logs | Yes | No | No | Yes |
