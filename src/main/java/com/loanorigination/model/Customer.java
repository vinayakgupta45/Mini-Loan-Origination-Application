package com.loanorigination.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Represents a customer record from the CUSTOMER table.
 */
public class Customer {
    private Long customerId;
    private String customerName;
    private LocalDate dateOfBirth;
    private String mobileNumber;
    private LocalDateTime createdAt;

    public Customer() {
    }

    public Customer(String customerName, LocalDate dateOfBirth, String mobileNumber) {
        this.customerName = customerName;
        this.dateOfBirth = dateOfBirth;
        this.mobileNumber = mobileNumber;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        this.customerId = customerId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public void setDateOfBirth(LocalDate dateOfBirth) {
        this.dateOfBirth = dateOfBirth;
    }

    public String getMobileNumber() {
        return mobileNumber;
    }

    public void setMobileNumber(String mobileNumber) {
        this.mobileNumber = mobileNumber;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
