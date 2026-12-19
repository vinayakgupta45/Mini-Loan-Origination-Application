package com.loanorigination.dao;

import com.loanorigination.config.DatabaseConfig;
import com.loanorigination.model.Customer;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Data Access Object for the CUSTOMER table using JDBC PreparedStatements.
 */
public class CustomerDao {

    public Customer insert(Customer customer) throws SQLException {
        String sql = "INSERT INTO CUSTOMER (customer_name, date_of_birth, mobile_number) VALUES (?, ?, ?)";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, customer.getCustomerName());
            ps.setDate(2, Date.valueOf(customer.getDateOfBirth()));
            ps.setString(3, customer.getMobileNumber());

            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    long generatedId = keys.getLong(1);
                    customer.setCustomerId(generatedId);
                    return findById(generatedId).orElse(customer);
                }
            }
            return customer;
        }
    }

    public Optional<Customer> findById(long customerId) throws SQLException {
        String sql = "SELECT customer_id, customer_name, date_of_birth, mobile_number, created_at "
                + "FROM CUSTOMER WHERE customer_id = ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, customerId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        }
    }

    public Optional<Customer> findByMobileNumber(String mobileNumber) throws SQLException {
        String sql = "SELECT customer_id, customer_name, date_of_birth, mobile_number, created_at "
                + "FROM CUSTOMER WHERE mobile_number = ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, mobileNumber);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        }
    }

    public List<Customer> findByName(String nameKeyword) throws SQLException {
        String sql = "SELECT customer_id, customer_name, date_of_birth, mobile_number, created_at "
                + "FROM CUSTOMER WHERE LOWER(customer_name) LIKE LOWER(?) ORDER BY customer_id";

        List<Customer> customers = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, "%" + nameKeyword.trim() + "%");

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    customers.add(mapRow(rs));
                }
            }
        }
        return customers;
    }

    public List<Customer> findAll() throws SQLException {
        String sql = "SELECT customer_id, customer_name, date_of_birth, mobile_number, created_at "
                + "FROM CUSTOMER ORDER BY customer_id";

        List<Customer> customers = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                customers.add(mapRow(rs));
            }
        }
        return customers;
    }

    public boolean existsByMobileNumber(String mobileNumber) throws SQLException {
        String sql = "SELECT 1 FROM CUSTOMER WHERE mobile_number = ? LIMIT 1";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, mobileNumber);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private Customer mapRow(ResultSet rs) throws SQLException {
        Customer customer = new Customer();
        customer.setCustomerId(rs.getLong("customer_id"));
        customer.setCustomerName(rs.getString("customer_name"));
        Date dob = rs.getDate("date_of_birth");
        if (dob != null) {
            customer.setDateOfBirth(dob.toLocalDate());
        }
        customer.setMobileNumber(rs.getString("mobile_number"));
        Timestamp createdAt = rs.getTimestamp("created_at");
        if (createdAt != null) {
            customer.setCreatedAt(createdAt.toLocalDateTime());
        }
        return customer;
    }
}
