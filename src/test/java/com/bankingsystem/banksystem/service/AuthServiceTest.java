package com.bankingsystem.banksystem.service;

import com.bankingsystem.banksystem.dto.AuthResponse;
import com.bankingsystem.banksystem.dto.LoginRequest;
import com.bankingsystem.banksystem.entity.Customer;
import com.bankingsystem.banksystem.exception.CustomerNotEligibleForLoginException;
import com.bankingsystem.banksystem.exception.InvalidCredentialsException;
import com.bankingsystem.banksystem.repository.CustomerRepository;
import com.bankingsystem.banksystem.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private JwtService jwtService;

    private PasswordEncoder passwordEncoder;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        authService = new AuthService(customerRepository, passwordEncoder, jwtService);
    }

    @Test
    @DisplayName("login succeeds for APPROVED customer and returns signed JWT without password")
    void login_SucceedsForApprovedCustomer() {
        String rawPassword = "ValidPassword123!";
        String encodedPassword = passwordEncoder.encode(rawPassword);

        Customer customer = new Customer(
                "Jane Doe",
                "jane.doe@example.com",
                encodedPassword,
                "+1234567890",
                Customer.OnboardingStatus.APPROVED,
                Customer.Role.CUSTOMER
        );
        customer.setCreatedAt(Instant.now());

        when(customerRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(customer));
        when(jwtService.generateToken(customer)).thenReturn("mock.signed.jwt.token");
        when(jwtService.getExpirationMs()).thenReturn(3600000L);

        LoginRequest request = new LoginRequest("Jane.Doe@Example.com", rawPassword);
        AuthResponse response = authService.login(request);

        assertThat(response).isNotNull();
        assertThat(response.getAccessToken()).isEqualTo("mock.signed.jwt.token");
        assertThat(response.getTokenType()).isEqualTo("Bearer");
        assertThat(response.getEmail()).isEqualTo("jane.doe@example.com");
        assertThat(response.getRole()).isEqualTo(Customer.Role.CUSTOMER);
        assertThat(response.getOnboardingStatus()).isEqualTo(Customer.OnboardingStatus.APPROVED);
    }

    @Test
    @DisplayName("login rejects non-existent email with generic 401 InvalidCredentialsException")
    void login_FailsOnUnknownEmail() {
        when(customerRepository.findByEmail("unknown@example.com")).thenReturn(Optional.empty());

        LoginRequest request = new LoginRequest("unknown@example.com", "Password123!");

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Invalid email or password.");
    }

    @Test
    @DisplayName("login rejects incorrect password with generic 401 InvalidCredentialsException")
    void login_FailsOnWrongPassword() {
        Customer customer = new Customer(
                "Jane Doe",
                "jane.doe@example.com",
                passwordEncoder.encode("RealPassword123!"),
                null,
                Customer.OnboardingStatus.APPROVED,
                Customer.Role.CUSTOMER
        );

        when(customerRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(customer));

        LoginRequest request = new LoginRequest("jane.doe@example.com", "WrongPassword123!");

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Invalid email or password.");
    }

    @Test
    @DisplayName("login rejects PENDING customer with CustomerNotEligibleForLoginException")
    void login_FailsOnPendingCustomer() {
        Customer customer = new Customer(
                "Pending User",
                "pending@example.com",
                passwordEncoder.encode("Password123!"),
                null,
                Customer.OnboardingStatus.PENDING,
                Customer.Role.CUSTOMER
        );

        when(customerRepository.findByEmail("pending@example.com")).thenReturn(Optional.of(customer));

        LoginRequest request = new LoginRequest("pending@example.com", "Password123!");

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(CustomerNotEligibleForLoginException.class)
                .hasMessageContaining("pending approval");
    }

    @Test
    @DisplayName("login rejects REJECTED customer with CustomerNotEligibleForLoginException")
    void login_FailsOnRejectedCustomer() {
        Customer customer = new Customer(
                "Rejected User",
                "rejected@example.com",
                passwordEncoder.encode("Password123!"),
                null,
                Customer.OnboardingStatus.REJECTED,
                Customer.Role.CUSTOMER
        );

        when(customerRepository.findByEmail("rejected@example.com")).thenReturn(Optional.of(customer));

        LoginRequest request = new LoginRequest("rejected@example.com", "Password123!");

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(CustomerNotEligibleForLoginException.class)
                .hasMessageContaining("was rejected");
    }
}
