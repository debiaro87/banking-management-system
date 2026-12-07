package com.bank.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC steps shared by all DAO classes. Values are always passed as parameters
 * of a PreparedStatement, never joined into the SQL text, which prevents SQL injection.
 */
final class Jdbc {

    /** Turns the current row of a result into a Java object. */
    interface RowMapper<T> {
        T map(ResultSet row) throws SQLException;
    }

    private Jdbc() {
    }

    /** Runs an INSERT and returns the id MySQL generated. */
    static long insert(Connection connection, String sql, Object... values) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(statement, values);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("No id was generated.");
                }
                return keys.getLong(1);
            }
        }
    }

    /** Runs an UPDATE and returns the number of rows changed. */
    static int update(Connection connection, String sql, Object... values) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, values);
            return statement.executeUpdate();
        }
    }

    static <T> List<T> list(Connection connection, String sql, RowMapper<T> mapper, Object... values)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, values);
            try (ResultSet rows = statement.executeQuery()) {
                List<T> result = new ArrayList<>();
                while (rows.next()) {
                    result.add(mapper.map(rows));
                }
                return result;
            }
        }
    }

    /** For queries that return at most one row. */
    static <T> Optional<T> one(Connection connection, String sql, RowMapper<T> mapper, Object... values)
            throws SQLException {
        return list(connection, sql, mapper, values).stream().findFirst();
    }

    static long count(Connection connection, String sql, Object... values) throws SQLException {
        return one(connection, sql, row -> row.getLong(1), values).orElse(0L);
    }

    private static void bind(PreparedStatement statement, Object[] values) throws SQLException {
        for (int i = 0; i < values.length; i++) {
            // JDBC parameters are numbered from 1; enums are stored as their names.
            Object value = values[i] instanceof Enum<?> e ? e.name() : values[i];
            statement.setObject(i + 1, value);
        }
    }
}
