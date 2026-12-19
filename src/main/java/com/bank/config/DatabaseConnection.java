package com.bank.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Provides JDBC connections to MySQL using externalized DatabaseConfig settings.
 */
public final class DatabaseConnection {

    private DatabaseConnection() {
    }

    /**
     * Opens a new JDBC connection using the configured application database settings.
     */
    public static Connection getConnection() throws SQLException {
        return getConnection(DatabaseConfig.loadDefault());
    }

    /**
     * Opens a new JDBC connection using the provided DatabaseConfig.
     */
    public static Connection getConnection(DatabaseConfig config) throws SQLException {
        return DriverManager.getConnection(config.getUrl(), config.getUser(), config.getPassword());
    }

    /**
     * Tests database connectivity with a simple lightweight query.
     *
     * @return true if a connection is opened and SELECT 1 succeeds
     */
    public static boolean testConnection(DatabaseConfig config) throws SQLException {
        try (Connection conn = getConnection(config);
             PreparedStatement stmt = conn.prepareStatement("SELECT 1");
             ResultSet rs = stmt.executeQuery()) {
            return rs.next() && rs.getInt(1) == 1;
        }
    }
}
