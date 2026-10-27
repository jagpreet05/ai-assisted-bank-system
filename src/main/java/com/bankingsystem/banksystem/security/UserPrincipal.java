package com.bankingsystem.banksystem.security;

import com.bankingsystem.banksystem.entity.Customer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.Collections;

/**
 * Spring Security UserDetails adapter representing an authenticated customer.
 */
public class UserPrincipal implements UserDetails {

    private final Long customerId;
    private final String email;
    private final String passwordHash;
    private final Customer.Role role;
    private final Customer.OnboardingStatus onboardingStatus;
    private final Collection<? extends GrantedAuthority> authorities;

    public UserPrincipal(Long customerId,
                         String email,
                         String passwordHash,
                         Customer.Role role,
                         Customer.OnboardingStatus onboardingStatus) {
        this.customerId = customerId;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role != null ? role : Customer.Role.CUSTOMER;
        this.onboardingStatus = onboardingStatus;
        this.authorities = Collections.singletonList(new SimpleGrantedAuthority("ROLE_" + this.role.name()));
    }

    public static UserPrincipal fromEntity(Customer customer) {
        return new UserPrincipal(
                customer.getCustomerId(),
                customer.getEmail(),
                customer.getPasswordHash(),
                customer.getRole(),
                customer.getOnboardingStatus()
        );
    }

    public Long getCustomerId() {
        return customerId;
    }

    public Customer.Role getRole() {
        return role;
    }

    public Customer.OnboardingStatus getOnboardingStatus() {
        return onboardingStatus;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return onboardingStatus != Customer.OnboardingStatus.REJECTED;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return onboardingStatus == Customer.OnboardingStatus.APPROVED;
    }
}
