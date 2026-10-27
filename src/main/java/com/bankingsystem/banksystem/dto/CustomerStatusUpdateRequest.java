package com.bankingsystem.banksystem.dto;

import com.bankingsystem.banksystem.entity.Customer;
import jakarta.validation.constraints.NotNull;

/**
 * Request payload for updating a customer's onboarding status in the simulated admin workflow.
 */
public class CustomerStatusUpdateRequest {

    @NotNull(message = "Onboarding status is required")
    private Customer.OnboardingStatus status;

    public CustomerStatusUpdateRequest() {
    }

    public CustomerStatusUpdateRequest(Customer.OnboardingStatus status) {
        this.status = status;
    }

    public Customer.OnboardingStatus getStatus() {
        return status;
    }

    public void setStatus(Customer.OnboardingStatus status) {
        this.status = status;
    }
}
