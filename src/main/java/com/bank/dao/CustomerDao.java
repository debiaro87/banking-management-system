package com.bank.dao;

import com.bank.model.Customer;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** SQL for the customers table. */
public class CustomerDao {

    private static final String SELECT =
            "SELECT id, user_id, full_name, phone, address, created_at FROM customers ";

    public long insert(Connection connection, Customer customer) throws SQLException {
        return Jdbc.insert(connection,
                "INSERT INTO customers (user_id, full_name, phone, address) VALUES (?, ?, ?, ?)",
                customer.userId(), customer.fullName(), customer.phone(), customer.address());
    }

    public boolean update(Connection connection, Customer customer) throws SQLException {
        return Jdbc.update(connection,
                "UPDATE customers SET full_name = ?, phone = ?, address = ? WHERE id = ?",
                customer.fullName(), customer.phone(), customer.address(), customer.id()) == 1;
    }

    public Optional<Customer> findById(Connection connection, long id) throws SQLException {
        return Jdbc.one(connection, SELECT + "WHERE id = ?", this::map, id);
    }

    public Optional<Customer> findByUserId(Connection connection, long userId) throws SQLException {
        return Jdbc.one(connection, SELECT + "WHERE user_id = ?", this::map, userId);
    }

    public List<Customer> findAll(Connection connection) throws SQLException {
        return Jdbc.list(connection, SELECT + "ORDER BY full_name", this::map);
    }

    /** Finds customers whose name or phone contains the keyword. */
    public List<Customer> search(Connection connection, String keyword) throws SQLException {
        // %, _ and ! are special in LIKE, so they are escaped to be searched literally.
        String pattern = "%" + keyword.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        return Jdbc.list(connection,
                SELECT + "WHERE full_name LIKE ? ESCAPE '!' OR phone LIKE ? ESCAPE '!' ORDER BY full_name",
                this::map, pattern, pattern);
    }

    public long count(Connection connection) throws SQLException {
        return Jdbc.count(connection, "SELECT COUNT(*) FROM customers");
    }

    private Customer map(ResultSet row) throws SQLException {
        return new Customer(row.getLong("id"), row.getLong("user_id"), row.getString("full_name"),
                row.getString("phone"), row.getString("address"),
                row.getTimestamp("created_at").toLocalDateTime());
    }
}
