# Banking Management System (BMS)

An academic, role-based JavaFX desktop Banking Management System backed by MySQL 8 and JDBC, using **Ethiopian Birr (ETB)** as the operating currency.

---

## 1. Technology Stack & Compatibility

- **Java Source / Target:** Java 17 (`<maven.compiler.release>17</maven.compiler.release>`), built cleanly on JDK 21 (`21.0.12.1`)
- **UI Framework:** JavaFX `21.0.6` (FXML + CSS)
- **Build Tool:** Apache Maven `3.10.3`
- **Database:** MySQL Server `8.0.46` + MySQL Connector/J `9.3.0` (JDBC `PreparedStatement` + `SELECT ... FOR UPDATE`)
- **Security:** `jBCrypt 0.4` password hashing, configurable password/lockout/timeout policies, and Service-Layer Role-Based Access Control (RBAC)
- **Testing:** JUnit 5 (`5.11.4`)

---

## 2. Project Structure

```text
BankingManagementSystem/
├── pom.xml
├── .gitignore
├── README.md
├── database/
│   ├── schema.sql               # Full 10-table main database schema (banking_management_system)
│   ├── schema_test.sql          # Full 10-table isolated test schema (banking_management_system_test)
│   ├── migration_v1_1.sql       # Non-destructive v1.1.0 migration adding 5 enhancement tables + defaults
│   ├── setup_users.sql          # Least-privilege MySQL user (bms_app: SELECT, INSERT, UPDATE)
│   └── sample_data.sql          # Synthetic demonstration users, customers, accounts, transactions, settings
├── docs/
│   ├── ARCHITECTURE_AND_DESIGN.md
│   └── USER_MANUAL_AND_DEMO.md
└── src/
    ├── main/
    │   ├── java/com/bank/
    │   │   ├── config/          # DatabaseConfig, DatabaseConnection
    │   │   ├── controller/      # Login, 4 Role Dashboards, SceneNavigator, FeatureDialogs, StaffAccountDialogs, UiUtil
    │   │   ├── dao/             # DAO interfaces, JDBC implementations, JdbcTransactionRunner
    │   │   ├── launcher/        # Launcher, MainApp
    │   │   ├── model/           # Domain entities & enums (User, Customer, Account, BankTransaction, SystemSettings, etc.)
    │   │   ├── service/         # Auth, User, Customer, Account, Transaction, Report, AuditLog, Settings, LoginHistory, Notification, Backup, SecureId
    │   │   └── util/            # PasswordUtil, MoneyUtil, ValidationUtil, SessionManager, ReportExporter, AppLogger
    │   └── resources/
    │       ├── css/styles.css
    │       ├── fxml/
    │       └── database.properties.example
    └── test/
        ├── java/com/bank/       # Unit, service/security/rollback, export/timeout, and MySQL integration tests
        └── resources/
            └── database.test.properties.example
```

---

## 3. Database Setup & Non-Destructive Migration

Ensure the Windows **MySQL80** service is running, then run the appropriate scripts in **MySQL Workbench** or the **`mysql` CLI**:

### Fresh Setup
```powershell
mysql -u root -p < database/schema.sql
mysql -u root -p < database/schema_test.sql
```
Edit `database/setup_users.sql` to set your local password for `'bms_app'@'localhost'` (`SELECT, INSERT, UPDATE` only), then run:
```powershell
mysql -u root -p < database/setup_users.sql
mysql -u root -p < database/sample_data.sql
```

### Upgrading an Existing v1.0.0 Database
If the original 5 tables already exist with data, run the additive, non-destructive migration script instead of dropping anything:
```powershell
mysql -u root -p < database/migration_v1_1.sql
```
This adds `system_settings`, `login_history`, `notifications`, `backup_history`, and `biometric_enrollments` to both `banking_management_system` and `banking_management_system_test`, and seeds 16 default `system_settings` rows in `banking_management_system` (while `SystemSettingsService.reload()` auto-seeds defaults if `system_settings` is empty).

---

## 4. Application Configuration (No Hardcoded Passwords)

1. Copy `src/main/resources/database.properties.example` to `src/main/resources/database.properties` (or `./database.properties`).
2. Update `db.password` to match your `'bms_app'@'localhost'` password.
3. For MySQL integration tests, copy `src/test/resources/database.test.properties.example` to `src/test/resources/database.test.properties` and set the same `db.password`.
4. Alternatively, set environment variables `BMS_DB_URL`, `BMS_DB_USER`, `BMS_DB_PASSWORD` (and `BMS_TEST_DB_*` for tests).

Both `database.properties` and `database.test.properties` are excluded in `.gitignore`.

---

## 5. Build, Test, Package, and Run

Run from `C:\Banking_Management_System\BankingManagementSystem`:

```powershell
# Compile & run full unit, security, and live MySQL integration tests
mvn clean test

# Build runnable fat JAR package
mvn clean package

# Launch the JavaFX Desktop Application
mvn javafx:run
```

---

## 6. Implemented Features (v1.1.0)

- **Core Banking & RBAC:** BCrypt login, 4 role dashboards (`ADMIN`, `TELLER`, `CUSTOMER`, `MANAGER`), customer registration & strict customer data isolation, Savings/Current accounts, atomic deposits/withdrawals/transfers (`SELECT ... FOR UPDATE`), immutable ledger + controlled reversals, audit trail.
- **Receipts & Filters:** Deposit, withdrawal, and transfer receipts dynamically include account owner full name(s) and account type(s) both on completion and from Transaction History; **Clear Filters** button across all 4 dashboards; **Total Active Balances** accurately sums `ACTIVE` accounts only.
- **System Settings (Admin):** Configurable bank profile, ETB transaction min/max limits, session timeout, password policy, and max failed login attempts persisted in MySQL and logged in `audit_logs`.
- **Login History & Session Timeout:** Records `SUCCESS`, `FAILED`, and `BLOCKED` attempts (with failure reason and auth method), enforces failed-attempt lockout, tracks inactivity timeout, and records `logout_at` / `logout_reason`.
- **Notification Center:** Persistent user-scoped alerts for deposits, withdrawals, sent/received transfers, account status changes, and admin announcements with unread badge counts and strict ownership isolation.
- **Advanced Financial Reports:** Daily/weekly/monthly/custom summaries, status totals, per-account activity volume, and **CSV / PDF 1.4 export** formatted in ETB.
- **Database Backup & Recovery (Admin):** Timestamped, SHA-256 checksummed JDBC SQL snapshots under `./backups`, integrity validation before restore, automatic pre-restore safety backup, and explicit confirmation.
- **BMS SecureID (Simulated Biometric Demo):** Software simulation for `ADMIN`, `TELLER`, `MANAGER`, and `CUSTOMER` featuring enrollment/disablement, duplicate prevention, animated scan dialog, and full enforcement of active status & lockout rules.

---

## 7. Synthetic Demonstration Accounts (From `database/sample_data.sql`)

> Academic synthetic accounts only. Change or disable in non-demo environments.

| Username | Password | Role | Notes |
|---|---|---|---|
| `admin1` | `Admin@1234` | `ADMIN` | Users, accounts, audit logs, login history, settings, backup/recovery |
| `teller1` | `Teller@1234` | `TELLER` | Customer registration, account opening, deposits, withdrawals, transfers, reversals |
| `manager1` | `Manager@1234` | `MANAGER` | Read-only operational overview, reports (CSV/PDF export), audit review |
| `customer1` | `Cust@1234` | `CUSTOMER` | Own accounts (`100100000001`, `200100000002`), own statements & profile |
| `customer2` | `Cust@1234` | `CUSTOMER` | Own account (`100100000003`) — isolated from `customer1` |
| `inactive_teller` | `Teller@1234` | `TELLER` | `INACTIVE` status — demonstrates denied login |

---

## 8. Known Limitations

- Academic desktop prototype; does not integrate with external interbank switches, ATM networks, SMS/email gateways, or real payment rails.
- Single-branch simulation without automated interest accrual or overdraft credit lines.
- **BMS SecureID** is a software simulation using BCrypt-hashed random tokens and a UI scan progress bar—it does not capture real fingerprint hardware images or templates.
- **Database Backup & Recovery** exports/restores pure JDBC `INSERT ... ON DUPLICATE KEY UPDATE` snapshots so it works with least-privilege `bms_app` (`SELECT, INSERT, UPDATE`) without requiring `DROP`/`DELETE` or `mysqldump` credentials on the PATH; it assumes tables already exist from `schema.sql` / `migration_v1_1.sql`.
