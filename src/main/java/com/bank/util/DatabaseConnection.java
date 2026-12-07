package com.bank.util;

import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

/** The single place where the application opens connections to MySQL. */
public final class DatabaseConnection {

    private static final Logger LOGGER = Logger.getLogger(DatabaseConnection.class.getName());

    private DatabaseConnection() {
    }

    /**
     * Opens a new connection. The caller must close it, normally with try-with-resources.
     */
    public static Connection getConnection() throws SQLException, IOException {
        DatabaseConfig config = DatabaseConfig.load(DatabaseConfig.DEFAULT_PATH);
        return DriverManager.getConnection(config.url(), config.username(), config.password());
    }

    /** Result of a connection test, with a message that is safe to show to the user. */
    public record Status(boolean connected, String message) {
    }

    public static Status test() {
        try (Connection connection = getConnection()) {
            String version = connection.getMetaData().getDatabaseProductVersion();
            return new Status(true, "Connected to MySQL " + version
                    + ", database '" + connection.getCatalog() + "'.");
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "Database configuration problem", e);
            return new Status(false, e.getMessage());
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Database connection failed", e);
            return new Status(false, describe(e));
        }
    }

    /** Turns a technical SQL error into a short, understandable message. */
    static String describe(SQLException e) {
        if (e.getErrorCode() == 1049) {
            return "The database does not exist. Run sql/01_create_database.sql first.";
        }
        if (e.getErrorCode() == 1045 || e.getErrorCode() == 1044) {
            return "MySQL refused access. Check the username and password in config/database.properties.";
        }
        if (e.getSQLState() != null && e.getSQLState().startsWith("08")) {
            return "Cannot reach MySQL. Check that the server is running and that db.url is correct.";
        }
        return "A database error occurred. See the console log for details.";
    }
}
