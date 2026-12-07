package com.bank.util;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Database settings read from a local file, so that no password is written in the source code.
 */
public record DatabaseConfig(String url, String username, String password) {

    /** Relative to the project root (the folder that contains pom.xml). */
    public static final Path DEFAULT_PATH = Path.of("config", "database.properties");

    public static DatabaseConfig load(Path path) throws IOException {
        if (!Files.exists(path)) {
            throw new IOException("Configuration file not found: " + path
                    + ". Copy database.properties.example to database.properties and edit it.");
        }
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        return new DatabaseConfig(
                required(properties, "db.url"),
                required(properties, "db.username"),
                properties.getProperty("db.password", ""));
    }

    private static String required(Properties properties, String key) throws IOException {
        String value = properties.getProperty(key, "").trim();
        if (value.isEmpty()) {
            throw new IOException("Missing setting '" + key + "' in the database configuration file.");
        }
        return value;
    }

    /** Overridden so the password can never end up in a log by accident. */
    @Override
    public String toString() {
        return "DatabaseConfig[url=" + url + ", username=" + username + "]";
    }
}
