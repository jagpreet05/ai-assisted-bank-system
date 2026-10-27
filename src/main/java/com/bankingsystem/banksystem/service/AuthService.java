package com.bankingsystem.banksystem.service;

import com.bankingsystem.banksystem.dto.AuthResponse;
import com.bankingsystem.banksystem.dto.LoginRequest;
import com.bankingsystem.banksystem.entity.Customer;
import com.bankingsystem.banksystem.exception.CustomerNotEligibleForLoginException;
import com.bankingsystem.banksystem.exception.InvalidCredentialsException;
import com.bankingsystem.banksystem.repository.CustomerRepository;
import com.bankingsystem.banksystem.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Service managing customer authentication and JWT issuance.
 */
@Service
public class AuthService {

    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(CustomerRepository customerRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService) {
        this.customerRepository = customerRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    /**
     * Authenticates customer credentials and issues a signed JWT.
     *
     * @param request login payload containing email and password
     * @return AuthResponse with JWT and customer identity details
     * @throws InvalidCredentialsException if email is not found or password does not match
     * @throws CustomerNotEligibleForLoginException if customer status is PENDING or REJECTED
     */
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.getEmail() != null
                ? request.getEmail().trim().toLowerCase(Locale.ROOT)
                : "";

        Customer customer = customerRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new InvalidCredentialsException("Invalid email or password."));

        if (!passwordEncoder.matches(request.getPassword(), customer.getPasswordHash())) {
            throw new InvalidCredentialsException("Invalid email or password.");
        }

        if (customer.getOnboardingStatus() == Customer.OnboardingStatus.PENDING) {
            throw new CustomerNotEligibleForLoginException(
                    "Login rejected: customer account onboarding is pending approval."
            );
        }

        if (customer.getOnboardingStatus() == Customer.OnboardingStatus.REJECTED) {
            throw new CustomerNotEligibleForLoginException(
                    "Login rejected: customer account onboarding was rejected."
            );
        }

        String token = jwtService.generateToken(customer);

        return new AuthResponse(
                token,
                jwtService.getExpirationMs(),
                customer.getCustomerId(),
                customer.getEmail(),
                customer.getRole(),
                customer.getOnboardingStatus()
        );
    }
}
