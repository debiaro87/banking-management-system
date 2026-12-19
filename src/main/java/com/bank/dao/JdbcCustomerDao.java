package com.bank.dao;

import com.bank.config.DatabaseConnection;
import com.bank.model.Customer;
import com.bank.model.CustomerStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC implementation of CustomerDao.
 */
public class JdbcCustomerDao implements CustomerDao {

    private final ConnectionProvider connectionProvider;

    public JdbcCustomerDao() {
        this(DatabaseConnection::getConnection);
    }

    public JdbcCustomerDao(ConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    @Override
    public Optional<Customer> findById(long id) {
        return findSingle("WHERE id = ?", id);
    }

    @Override
    public Optional<Customer> findByUserId(long userId) {
        return findSingle("WHERE user_id = ?", userId);
    }

    @Override
    public Optional<Customer> findByCustomerNumber(String customerNumber) {
        return findSingle("WHERE customer_number = ?", customerNumber);
    }

    @Override
    public Optional<Customer> findByPhone(String phone) {
        return findSingle("WHERE phone = ?", phone);
    }

    @Override
    public Optional<Customer> findByEmail(String email) {
        return findSingle("WHERE email = ?", email);
    }

    private Optional<Customer> findSingle(String whereClause, Object param) {
        String sql = "SELECT id, user_id, customer_number, full_name, phone, email, address, status, created_at, updated_at "
                + "FROM customers " + whereClause;
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DaoException("Failed to look up customer record.", ex);
        }
    }

    @Override
    public List<Customer> findAll() {
        return search(null);
    }

    @Override
    public List<Customer> search(String keyword) {
        StringBuilder sql = new StringBuilder(
                "SELECT id, user_id, customer_number, full_name, phone, email, address, status, created_at, updated_at "
                        + "FROM customers WHERE 1=1");
        boolean hasKeyword = keyword != null && !keyword.trim().isEmpty();
        if (hasKeyword) {
            sql.append(" AND (customer_number LIKE ? OR full_name LIKE ? OR phone LIKE ? OR email LIKE ?)");
        }
        sql.append(" ORDER BY id ASC");

        List<Customer> list = new ArrayList<>();
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            if (hasKeyword) {
                String pattern = "%" + keyword.trim() + "%";
                ps.setString(1, pattern);
                ps.setString(2, pattern);
                ps.setString(3, pattern);
                ps.setString(4, pattern);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException ex) {
            throw new DaoException("Failed to search customers.", ex);
        }
    }

    @Override
    public Customer create(Customer customer) {
        try (Connection conn = connectionProvider.getConnection()) {
            return createWithConnection(customer, conn);
        } catch (SQLException ex) {
            throw new DaoException("Failed to create customer record.", ex);
        }
    }

    @Override
    public Customer create(Customer customer, TransactionContext context) {
        try {
            return createWithConnection(customer, JdbcHelper.extractConnection(context));
        } catch (SQLException ex) {
            throw new DaoException("Failed to create customer record within transaction.", ex);
        }
    }

    private Customer createWithConnection(Customer customer, Connection conn) throws SQLException {
        String sql = "INSERT INTO customers (user_id, customer_number, full_name, phone, email, address, status) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            JdbcHelper.setNullableLong(ps, 1, customer.getUserId());
            ps.setString(2, customer.getCustomerNumber());
            ps.setString(3, customer.getFullName());
            ps.setString(4, customer.getPhone());
            if (customer.getEmail() == null) {
                ps.setNull(5, Types.VARCHAR);
            } else {
                ps.setString(5, customer.getEmail());
            }
            ps.setString(6, customer.getAddress());
            ps.setString(7, customer.getStatus().name());
            ps.executeUpdate();
            customer.setId(JdbcHelper.extractGeneratedId(ps));
            return customer;
        }
    }

    @Override
    public void update(Customer customer) {
        String sql = "UPDATE customers SET full_name = ?, phone = ?, email = ?, address = ?, status = ? WHERE id = ?";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, customer.getFullName());
            ps.setString(2, customer.getPhone());
            if (customer.getEmail() == null) {
                ps.setNull(3, Types.VARCHAR);
            } else {
                ps.setString(3, customer.getEmail());
            }
            ps.setString(4, customer.getAddress());
            ps.setString(5, customer.getStatus().name());
            ps.setLong(6, customer.getId());
            ps.executeUpdate();
        } catch (SQLException ex) {
            throw new DaoException("Failed to update customer profile.", ex);
        }
    }

    @Override
    public void updateStatus(long customerId, CustomerStatus status) {
        String sql = "UPDATE customers SET status = ? WHERE id = ?";
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setLong(2, customerId);
            ps.executeUpdate();
        } catch (SQLException ex) {
            throw new DaoException("Failed to update customer status.", ex);
        }
    }

    @Override
    public long countAll() {
        return countQuery("SELECT COUNT(*) FROM customers");
    }

    @Override
    public long countActive() {
        return countQuery("SELECT COUNT(*) FROM customers WHERE status = 'ACTIVE'");
    }

    private long countQuery(String sql) {
        try (Connection conn = connectionProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getLong(1) : 0L;
        } catch (SQLException ex) {
            throw new DaoException("Failed to count customer records.", ex);
        }
    }

    private Customer mapRow(ResultSet rs) throws SQLException {
        Customer c = new Customer();
        c.setId(rs.getLong("id"));
        c.setUserId(JdbcHelper.getNullableLong(rs, "user_id"));
        c.setCustomerNumber(rs.getString("customer_number"));
        c.setFullName(rs.getString("full_name"));
        c.setPhone(rs.getString("phone"));
        c.setEmail(rs.getString("email"));
        c.setAddress(rs.getString("address"));
        c.setStatus(CustomerStatus.valueOf(rs.getString("status")));
        c.setCreatedAt(JdbcHelper.toLocalDateTime(rs.getTimestamp("created_at")));
        c.setUpdatedAt(JdbcHelper.toLocalDateTime(rs.getTimestamp("updated_at")));
        return c;
    }
}
