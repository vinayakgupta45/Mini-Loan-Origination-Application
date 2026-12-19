package com.loanorigination.service;

import com.loanorigination.dao.CustomerDao;
import com.loanorigination.model.Customer;
import com.loanorigination.utility.InputValidator;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Business service for managing customers and enforcing customer-level validations.
 */
public class CustomerService {

    private final CustomerDao customerDao;

    public CustomerService() {
        this(new CustomerDao());
    }

    public CustomerService(CustomerDao customerDao) {
        this.customerDao = customerDao;
    }

    /**
     * Validates and creates a new customer.
     */
    public Customer addCustomer(String customerName, LocalDate dateOfBirth, String mobileNumber)
            throws SQLException {
        if (!InputValidator.isNotBlank(customerName)) {
            throw new IllegalArgumentException("Customer name cannot be empty.");
        }

        if (!InputValidator.isDateOfBirthValid(dateOfBirth, LocalDate.now())) {
            throw new IllegalArgumentException("Date of birth cannot be null or in the future.");
        }

        String trimmedMobile = mobileNumber == null ? "" : mobileNumber.trim();
        if (!InputValidator.isValidMobileNumber(trimmedMobile)) {
            throw new IllegalArgumentException("Mobile number must contain exactly 10 digits.");
        }

        if (customerDao.existsByMobileNumber(trimmedMobile)) {
            throw new IllegalArgumentException("A customer with mobile number " + trimmedMobile + " already exists.");
        }

        Customer customer = new Customer(customerName.trim(), dateOfBirth, trimmedMobile);
        return customerDao.insert(customer);
    }

    public Optional<Customer> findById(long customerId) throws SQLException {
        if (customerId <= 0) {
            throw new IllegalArgumentException("Customer ID must be positive.");
        }
        return customerDao.findById(customerId);
    }

    public Optional<Customer> findByMobileNumber(String mobileNumber) throws SQLException {
        String trimmedMobile = mobileNumber == null ? "" : mobileNumber.trim();
        if (!InputValidator.isValidMobileNumber(trimmedMobile)) {
            throw new IllegalArgumentException("Mobile number must contain exactly 10 digits.");
        }
        return customerDao.findByMobileNumber(trimmedMobile);
    }

    public List<Customer> searchByName(String nameKeyword) throws SQLException {
        if (!InputValidator.isNotBlank(nameKeyword)) {
            throw new IllegalArgumentException("Search name cannot be empty.");
        }
        return customerDao.findByName(nameKeyword);
    }

    public List<Customer> getAllCustomers() throws SQLException {
        return customerDao.findAll();
    }
}
