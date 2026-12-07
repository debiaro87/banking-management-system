
package com.bank.service;

import java.util.Optional;
import com.bank.dao.UserDao;
import com.bank.model.Role;
import com.bank.model.User;
import com.bank.util.DatabaseConnection;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Locale;
import java.util.regex.Pattern;

public class AuthService {

    private final UserDao userDao = new UserDao();

    private static final Pattern USERNAME_PATTERN =
            Pattern.compile("^[a-zA-Z0-9_]{3,50}$");

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    /**
     * Creates the first administrator account.
     * Registration is rejected if an administrator already exists.
     *
     * @return generated administrator user ID
     */
    public long registerFirstAdmin(
            String username,
            String email,
            char[] password,
            char[] confirmPassword
    ) throws SQLException, IOException {

        validateRegistration(username, email, password, confirmPassword);

        String normalizedUsername = username.trim();
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);

        try (Connection connection = DatabaseConnection.getConnection()) {

            connection.setAutoCommit(false);

            try {
                long adminCount =
                        userDao.countByRole(connection, Role.ADMIN);

                if (adminCount > 0) {
                    throw new IllegalStateException(
                            "An administrator account already exists."
                    );
                }

                String passwordHash =
                        PasswordService.hashPassword(password);

                User admin = new User(
                        0,
                        normalizedUsername,
                        normalizedEmail,
                        passwordHash,
                        Role.ADMIN,
                        null
                );

                long adminId = userDao.insert(connection, admin);

                connection.commit();

                return adminId;

            } catch (SQLException | RuntimeException e) {

                connection.rollback();
                throw e;

            } finally {
                connection.setAutoCommit(true);
            }
        }
    }


    /**
     * Authenticates a user using their username or email and password.
     * Returns the user if the credentials are correct.
     */
    public Optional<User> authenticate(String login, char[] password)
            throws SQLException, IOException {

        if (login == null || login.trim().isEmpty()
                || password == null || password.length == 0) {
            return Optional.empty();
        }

        String normalizedLogin = login.trim();

        // Emails are stored in lowercase.
        if (normalizedLogin.contains("@")) {
            normalizedLogin = normalizedLogin.toLowerCase(Locale.ROOT);
        }

        try (Connection connection = DatabaseConnection.getConnection()) {

            Optional<User> user =
                    userDao.findByUsernameOrEmail(connection, normalizedLogin);

            if (user.isEmpty()) {
                return Optional.empty();
            }

            boolean passwordCorrect = PasswordService.verifyPassword(
                    password,
                    user.get().passwordHash()
            );

            return passwordCorrect ? user : Optional.empty();
        }
    }

    private void validateRegistration(
            String username,
            String email,
            char[] password,
            char[] confirmPassword
    ) {

        if (username == null ||
                !USERNAME_PATTERN.matcher(username.trim()).matches()) {

            throw new IllegalArgumentException(
                    "Username must contain 3–50 letters, numbers or underscores."
            );
        }

        if (email == null ||
                !EMAIL_PATTERN.matcher(email.trim()).matches()) {

            throw new IllegalArgumentException(
                    "Please enter a valid email address."
            );
        }

        if (password == null || password.length < 8) {
            throw new IllegalArgumentException(
                    "Password must contain at least 8 characters."
            );
        }

        if (confirmPassword == null ||
                !java.security.MessageDigest.isEqual(
                        passwordBytes(password),
                        passwordBytes(confirmPassword))) {

            throw new IllegalArgumentException(
                    "Passwords do not match."
            );
        }
    }

    private byte[] passwordBytes(char[] password) {
        return new String(password).getBytes(
                java.nio.charset.StandardCharsets.UTF_8
        );
    }
}
