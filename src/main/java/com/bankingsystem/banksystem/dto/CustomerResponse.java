package com.bankingsystem.banksystem.dto;

import com.bankingsystem.banksystem.entity.Customer;

import java.time.Instant;

/**
 * Response payload representing customer details.
 *
 * <p>Never exposes passwords or password hashes.
 */
public class CustomerResponse {

    private Long customerId;
    private String fullName;
    private String email;
    private String phone;
    private Customer.OnboardingStatus onboardingStatus;
    private Customer.Role role;
    private Instant createdAt;
    private Instant updatedAt;

    public CustomerResponse() {
    }

    public CustomerResponse(Long customerId,
                            String fullName,
                            String email,
                            String phone,
                            Customer.OnboardingStatus onboardingStatus,
                            Customer.Role role,
                            Instant createdAt,
                            Instant updatedAt) {
        this.customerId = customerId;
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.onboardingStatus = onboardingStatus;
        this.role = role;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static CustomerResponse fromEntity(Customer customer) {
        if (customer == null) {
            return null;
        }
        return new CustomerResponse(
                customer.getCustomerId(),
                customer.getFullName(),
                customer.getEmail(),
                customer.getPhone(),
                customer.getOnboardingStatus(),
                customer.getRole(),
                customer.getCreatedAt(),
                customer.getUpdatedAt()
        );
    }

    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        this.customerId = customerId;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public Customer.OnboardingStatus getOnboardingStatus() {
        return onboardingStatus;
    }

    public void setOnboardingStatus(Customer.OnboardingStatus onboardingStatus) {
        this.onboardingStatus = onboardingStatus;
    }

    public Customer.Role getRole() {
        return role;
    }

    public void setRole(Customer.Role role) {
        this.role = role;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
