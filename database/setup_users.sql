-- Banking Management System - Least-Privilege Application User Setup
-- Run this script as a MySQL administrator (e.g., root) AFTER running schema.sql and schema_test.sql.
-- Replace 'CHANGE_ME_LOCAL_PASSWORD' with a strong local password and put the same password
-- inside your untracked database.properties and database.test.properties files.

CREATE USER IF NOT EXISTS 'bms_app'@'localhost'
IDENTIFIED BY 'REPLACE_WITH_YOUR_LOCAL_PASSWORD';
-- Grant only non-destructive data manipulation rights (no DELETE, DROP, ALTER, CREATE, or GRANT OPTION)
GRANT SELECT, INSERT, UPDATE
    ON banking_management_system.*
    TO 'bms_app'@'localhost';

GRANT SELECT, INSERT, UPDATE
    ON banking_management_system_test.*
    TO 'bms_app'@'localhost';

FLUSH PRIVILEGES;
