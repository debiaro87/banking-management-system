package com.bank.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Loads database connection settings from environment variables or external properties files.
 * Never stores real database credentials in source code.
 */
public final class DatabaseConfig {

    private final String url;
    private final String user;
    private final String password;

    public DatabaseConfig(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    /**
     * Loads the main application database configuration.
     * Priority:
     * 1. Environment variables (BMS_DB_URL, BMS_DB_USER, BMS_DB_PASSWORD)
     * 2. Local ./database.properties file in working directory
     * 3. Classpath resource /database.properties
     */
    public static DatabaseConfig loadDefault() {
        return load("BMS_DB_URL", "BMS_DB_USER", "BMS_DB_PASSWORD", "database.properties");
    }

    /**
     * Loads the isolated test database configuration for integration tests.
     */
    public static DatabaseConfig loadTest() {
        return load("BMS_TEST_DB_URL", "BMS_TEST_DB_USER", "BMS_TEST_DB_PASSWORD", "database.test.properties");
    }

    private static DatabaseConfig load(String urlEnv, String userEnv, String passEnv, String fileName) {
        String envUrl = System.getenv(urlEnv);
        String envUser = System.getenv(userEnv);
        String envPass = System.getenv(passEnv);

        if (isNotBlank(envUrl) && isNotBlank(envUser) && envPass != null) {
            return new DatabaseConfig(envUrl.trim(), envUser.trim(), envPass);
        }

        Properties props = new Properties();
        Path workingDirFile = Path.of(fileName);
        if (Files.exists(workingDirFile)) {
            try (InputStream in = Files.newInputStream(workingDirFile)) {
                props.load(in);
                return fromProperties(props, workingDirFile.toAbsolutePath().toString());
            } catch (IOException e) {
                throw new IllegalStateException("Failed to read database configuration file: " + workingDirFile, e);
            }
        }

        try (InputStream in = DatabaseConfig.class.getClassLoader().getResourceAsStream(fileName)) {
            if (in != null) {
                props.load(in);
                return fromProperties(props, "classpath:" + fileName);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read classpath database configuration: " + fileName, e);
        }

        throw new IllegalStateException(
                "Database configuration not found. Copy src/main/resources/" + fileName + ".example to "
                        + "src/main/resources/" + fileName + " (or working directory) or set environment variables "
                        + urlEnv + ", " + userEnv + ", " + passEnv + ".");
    }

    private static DatabaseConfig fromProperties(Properties props, String source) {
        String url = props.getProperty("db.url");
        String user = props.getProperty("db.user");
        String password = props.getProperty("db.password");

        if (!isNotBlank(url) || !isNotBlank(user) || password == null || password.isEmpty()) {
            throw new IllegalStateException("Incomplete database configuration in " + source
                    + ". Required keys: db.url, db.user, db.password.");
        }
        return new DatabaseConfig(url.trim(), user.trim(), password);
    }

    private static boolean isNotBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }

    public String getUrl() {
        return url;
    }

    public String getUser() {
        return user;
    }

    public String getPassword() {
        return password;
    }
}
