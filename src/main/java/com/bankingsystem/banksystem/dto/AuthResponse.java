package com.bankingsystem.banksystem.dto;

import com.bankingsystem.banksystem.entity.Customer;

/**
 * Authentication response payload returning JWT access token and user identity.
 *
 * <p>Never returns passwords or password hashes.
 */
public class AuthResponse {

    private String accessToken;
    private String tokenType;
    private long expiresIn;
    private Long customerId;
    private String email;
    private Customer.Role role;
    private Customer.OnboardingStatus onboardingStatus;

    public AuthResponse() {
        this.tokenType = "Bearer";
    }

    public AuthResponse(String accessToken,
                        long expiresIn,
                        Long customerId,
                        String email,
                        Customer.Role role,
                        Customer.OnboardingStatus onboardingStatus) {
        this.accessToken = accessToken;
        this.tokenType = "Bearer";
        this.expiresIn = expiresIn;
        this.customerId = customerId;
        this.email = email;
        this.role = role;
        this.onboardingStatus = onboardingStatus;
    }

    public String getAccessToken() {
        return accessToken;
    }

    public void setAccessToken(String accessToken) {
        this.accessToken = accessToken;
    }

    public String getTokenType() {
        return tokenType;
    }

    public void setTokenType(String tokenType) {
        this.tokenType = tokenType;
    }

    public long getExpiresIn() {
        return expiresIn;
    }

    public void setExpiresIn(long expiresIn) {
        this.expiresIn = expiresIn;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        this.customerId = customerId;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Customer.Role getRole() {
        return role;
    }

    public void setRole(Customer.Role role) {
        this.role = role;
    }

    public Customer.OnboardingStatus getOnboardingStatus() {
        return onboardingStatus;
    }

    public void setOnboardingStatus(Customer.OnboardingStatus onboardingStatus) {
        this.onboardingStatus = onboardingStatus;
    }
}
