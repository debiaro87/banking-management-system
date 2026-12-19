# User Manual, Backup Guide & Viva Preparation (v1.1.0)

## 1. Role Guides

### Administrator (`admin1`)
- **Dashboard Overview:** Displays total users, registered customers, bank accounts, **Total Active Balances** (`ACTIVE` accounts only, excluding `SUSPENDED`/`INACTIVE`/`CLOSED`), and recent audit entries.
- **User Management:** Search users, create staff users (`ADMIN`, `TELLER`, `MANAGER`), update roles/statuses (self-deactivation blocked), and reset passwords in line with configured password policies.
- **Customers & Accounts:** Register/edit customers, open accounts, and manage account statuses (`ACTIVE`, `INACTIVE`, `SUSPENDED`, `CLOSED` — closing requires `ETB 0.00` balance).
- **Transaction Records & Audit Logs:** Filter transactions (with **Clear Filters**), inspect receipts, reverse eligible transactions, and review audit logs.
- **Login History:** Filter all `SUCCESS`, `FAILED`, and `BLOCKED` login attempts, authentication methods (`PASSWORD`, `SECURE_ID_DEMO`), and logout timestamps/reasons (`USER_LOGOUT`, `SESSION_TIMEOUT`).
- **System Settings:** Configure bank profile, min/max ETB limits for deposits/withdrawals/transfers, inactivity session timeout, password minimum length/special character rule, and max failed login attempts.
- **Backup & Recovery:** Create timestamped SQL backups, validate integrity before restore, and restore safely.
- **Notifications & BMS SecureID:** View personal notifications, broadcast announcements to active users, and manage simulated SecureID enrollment.

### Bank Teller (`teller1`)
- **Counter Operations:** Use **Account Lookup** to verify owner, status, and balance; execute **Deposits**, **Withdrawals**, and **Atomic Transfers** validated against configured ETB limits and account balances, with instant receipts showing account owner full name(s) and account type(s).
- **Customers & Accounts:** Search/register/edit customers and open `SAVINGS` or `CURRENT` accounts.
- **Transaction History:** Filter transactions (with **Clear Filters**), inspect receipts, and reverse eligible transactions.
- **Notifications & BMS SecureID:** View counter/security notifications and enroll/disable simulated SecureID.

### Customer (`customer1`, `customer2`)
- **My Accounts:** View total ETB balance and individual account statuses/balances.
- **Transactions & Statements:** Filter personal statements (with **Clear Filters**) and view receipts. Strict isolation prevents viewing any other customer's records.
- **My Profile, Notifications & BMS SecureID:** Update own phone/email/address, change password, view/mark own notifications read, and manage simulated SecureID.

### Bank Manager (`manager1`)
- **Operational Overview:** Read-only view of customer/account counts and total active portfolio balances.
- **Operational Reports:** Run **Daily**, **Weekly (7 Days)**, **Monthly**, or **Custom Date Range** reports with deposit/withdrawal/transfer totals, status breakdown (`SUCCESSFUL`, `REVERSED`, `FAILED`), **Account Activity Summary**, and **Export CSV** / **Export PDF** (saved under `./reports`).
- **Monitoring, Audit Trail, Notifications & BMS SecureID:** Monitor transactions (with **Clear Filters**), inspect receipts, review audit logs, view notifications, and manage simulated SecureID.

---

## 2. Database Backup & Recovery Procedure

1. Sign in as **Administrator** (`admin1`) and open **Backup & Recovery**.
2. **Create Backup:** Click **Create Backup**. `BackupService` exports rows from core/enhancement tables via JDBC into `./backups/bms_backup_<timestamp>.sql` with a `BMS_BACKUP_V1` header, creation timestamp, table row counts, and SHA-256 checksum, then logs the entry in `backup_history` and `audit_logs`.
3. **Validate Before Recovery:** Select any backup file and click **Validate Selected** to verify the file header, required core tables (`users`, `customers`, `accounts`, `transactions`), and SHA-256 checksum. Corrupted or modified files are rejected.
4. **Safe Recovery:** Click **Restore Selected** (or **Restore From File...**). After explicit confirmation:
   - An automatic **`PRE_RESTORE`** safety backup (`bms_prerestore_<timestamp>.sql`) is created first.
   - Statements execute inside a single JDBC transaction (`setAutoCommit(false)` -> `commit()` or `rollback()` on any SQL failure).
   - Both the `RESTORE` operation and `audit_logs` entry are recorded.

---

## 3. BMS SecureID (Simulated Biometric Authentication Demo)

- **Important:** BMS SecureID is a **software simulation** for academic demonstration. It does **not** capture real fingerprint images, store raw biometric data, or replace password authentication.
- **Enrollment:** Sign in with your normal username and password, click **BMS SecureID (Demo)** in the sidebar, enter a label, and click **Enroll Simulated Fingerprint**. Duplicate active enrollments are blocked.
- **Simulated Login:** On the login screen, click **Fingerprint Login (Demo)**, enter your username, choose **Simulate Matching Fingerprint Scan** or **Simulate Mismatched / Failed Scan**, and click **Start Simulated Scan**. An animated progress bar runs, and `SecureIdService` enforces active enrollment, active user/customer status, failed-attempt lockout, and role-based dashboard routing.

---

## 4. Suggested Demonstration Sequence

1. **Login, Lockout & SecureID:** Show invalid password (`T-02`), `inactive_teller` (`T-03`), and `Fingerprint Login (Demo)` for an enrolled user (both mismatch rejection and matching login).
2. **Administrator (`admin1`):** Show **Dashboard Overview** (`Total Active Balances` excluding Dawit's suspended ETB 5,000), **System Settings**, **Login History**, **Notification Center** broadcast, and **Backup & Recovery** (create + validate).
3. **Bank Teller (`teller1`):** Look up `100100000001`, execute a deposit, withdrawal, and atomic transfer to `100100000003`, demonstrating owner full names on every receipt, limit checks, and **Clear Filters** in Transaction History.
4. **Reversal:** Reverse an eligible transaction and verify duplicate reversal is rejected.
5. **Customer (`customer1`):** Verify strict isolation on accounts, statements, and notifications (showing the transfer notification).
6. **Manager (`manager1`):** Run Daily/Monthly reports, inspect the **Account Activity Summary** tab, and export both **CSV** and **PDF** files.

---

## 5. Common Viva Questions & Key Talking Points

1. **Why use `BigDecimal` instead of `double`?**
   Binary floating-point types (`double`/`float`) cannot represent base-10 fractions like `0.1` or `0.01` exactly, causing rounding drift. `BigDecimal` with `DECIMAL(15,2)` in MySQL guarantees exact ETB cent precision.
2. **How do you make transfers atomic and safe under concurrency?**
   `JdbcTransactionRunner` disables auto-commit, `JdbcAccountDao.findByIdForUpdate` locks both rows via `SELECT ... FOR UPDATE` in ascending account ID order (preventing deadlocks), updates both balances, inserts the transaction and audit log, and commits together—or rolls back on any error.
3. **Why enforce permissions in the service layer instead of only hiding JavaFX buttons?**
   UI hiding is cosmetic. Enforcing `SessionManager.requireRole(...)` and ownership checks inside `service/` guarantees unauthorized actions are rejected regardless of caller.
4. **How does session timeout protect the application?**
   `SessionManager` tracks `lastActivityTime` and compares it against the configured `security.session_timeout_minutes` from `system_settings`. Every service check rejects expired sessions, and `SceneNavigator` monitors UI inactivity to automatically log out and return to the login screen while recording `SESSION_TIMEOUT` in `login_history`.
5. **How is BMS SecureID structured for future hardware SDK integration?**
   `SecureIdService` depends on the `BiometricVerifier` interface. Today `SimulatedBiometricVerifier` handles BCrypt-hashed simulation tokens; a future hardware SDK can implement `BiometricVerifier` without changing controllers or database authorization logic.
