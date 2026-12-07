# Banking Management System Using Java

Academic banking simulation (currency: ETB). Not for real banking use.

## Requirements
- JDK 17 or newer
- MySQL 8
- IntelliJ IDEA (includes Maven)

## Setup
1. Open MySQL Workbench as root and run `sql/01_create_database.sql`, then `sql/02_create_tables.sql`.
2. Copy `config/database.properties.example` to `config/database.properties` and set the password.
3. In IntelliJ: File > Open > select this folder, then let Maven download the dependencies (internet needed once).
4. Run: Maven panel > Plugins > javafx > `javafx:run` (or run `com.bank.Launcher`).

The working directory must be the project root, so that `config/database.properties` is found.

## How Phase 1 works
`Launcher` -> `MainApp` loads `startup.fxml` -> `StartupController` -> `DatabaseConnection`
-> `DatabaseConfig` reads the settings file -> JDBC `DriverManager` connects to MySQL.

- `fx:controller` in the FXML names the controller class.
- `fx:id` fills the matching `@FXML` field; `onAction="#testConnection"` calls that method.

## Structure
    src/main/java/com/bank/{model,dao,service,controller,util}
    src/main/resources/com/bank/{view,css}
    config/   local database settings
    sql/      database scripts

## Database check (Phase 2)
Open `src/test/java/com/bank/DatabaseCheck.java` in IntelliJ and click the green arrow beside `main`.
It saves and reads sample rows, then rolls them back. (MySQL may still skip the id numbers it used.)

## Layers and tables
| Table | Model | DAO |
|---|---|---|
| users | User | UserDao |
| customers | Customer | CustomerDao |
| accounts | Account | AccountDao |
| transactions | Transaction | TransactionDao |

## Database relationships
    users 1 --- 0..1 customers 1 --- 0..1 accounts 1 --- * transactions
`transactions` points to accounts twice (source and destination). A deposit has no source
and a withdrawal has no destination. Money uses DECIMAL(15,2) and Java BigDecimal.

## Phases
1. Project setup and connection test
2. Database tables, models, DAOs (current)
3. Login, password hashing, roles
4. Customers and accounts
5. Deposit, withdrawal, transfer, balance
6. History, filters, receipts, statements
7. Dashboards and interface refinement
8. Testing and documentation

## Common problems
| Message | Fix |
|---|---|
| Configuration file not found | Do setup step 2; run from the project root |
| MySQL refused access | Password differs between MySQL and the settings file |
| Cannot reach MySQL | Start the MySQL service; check the port in `db.url` |
| JavaFX runtime components are missing | Run `Launcher`, not `MainApp` |
| Dependencies shown in red | Maven panel > Reload; check internet |
