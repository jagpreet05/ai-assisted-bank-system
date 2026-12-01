package com.bankingsystem.banksystem.service;

import com.bankingsystem.banksystem.dto.CustomerRegisterRequest;
import com.bankingsystem.banksystem.dto.CustomerResponse;
import com.bankingsystem.banksystem.entity.Customer;
import com.bankingsystem.banksystem.exception.DuplicateEmailException;
import com.bankingsystem.banksystem.repository.CustomerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    @Mock
    private CustomerRepository customerRepository;

    private PasswordEncoder passwordEncoder;
    private CustomerService customerService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        customerService = new CustomerService(customerRepository, passwordEncoder);
    }

    @Test
    @DisplayName("registerCustomer hashes password using BCrypt, sets PENDING status and CUSTOMER role")
    void registerCustomer_HashesPasswordAndSetsDefaults() {
        CustomerRegisterRequest request = new CustomerRegisterRequest(
                "Alice Smith",
                "Alice.Smith@Example.COM",
                "SecurePassword123!",
                "+1234567890"
        );

        when(customerRepository.existsByEmail("alice.smith@example.com")).thenReturn(false);
        when(customerRepository.save(any(Customer.class))).thenAnswer(invocation -> {
            Customer c = invocation.getArgument(0);
            c.setCreatedAt(Instant.now());
            c.setUpdatedAt(Instant.now());
            return c;
        });

        CustomerResponse response = customerService.registerCustomer(request);

        assertThat(response).isNotNull();
        assertThat(response.getFullName()).isEqualTo("Alice Smith");
        assertThat(response.getEmail()).isEqualTo("alice.smith@example.com");
        assertThat(response.getOnboardingStatus()).isEqualTo(Customer.OnboardingStatus.PENDING);
        assertThat(response.getRole()).isEqualTo(Customer.Role.CUSTOMER);

        ArgumentCaptor<Customer> captor = ArgumentCaptor.forClass(Customer.class);
        verify(customerRepository).save(captor.capture());
        Customer saved = captor.getValue();

        assertThat(saved.getEmail()).isEqualTo("alice.smith@example.com");
        assertThat(saved.getPasswordHash()).isNotEqualTo("SecurePassword123!");
        assertThat(passwordEncoder.matches("SecurePassword123!", saved.getPasswordHash())).isTrue();
        assertThat(saved.getOnboardingStatus()).isEqualTo(Customer.OnboardingStatus.PENDING);
        assertThat(saved.getRole()).isEqualTo(Customer.Role.CUSTOMER);
    }

    @Test
    @DisplayName("registerCustomer throws DuplicateEmailException on duplicate email")
    void registerCustomer_ThrowsDuplicateEmailException() {
        CustomerRegisterRequest request = new CustomerRegisterRequest(
                "Bob Jones",
                "bob@example.com",
                "Password123!",
                null
        );

        when(customerRepository.existsByEmail("bob@example.com")).thenReturn(true);

        assertThatThrownBy(() -> customerService.registerCustomer(request))
                .isInstanceOf(DuplicateEmailException.class)
                .hasMessageContaining("bob@example.com");

        verify(customerRepository, never()).save(any());
    }

    @Test
    @DisplayName("updateOnboardingStatus updates customer onboarding status")
    void updateOnboardingStatus_UpdatesStatus() {
        Customer customer = new Customer(
                "Charlie Brown",
                "charlie@example.com",
                "hash",
                null,
                Customer.OnboardingStatus.PENDING,
                Customer.Role.CUSTOMER
        );
        when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));
        when(customerRepository.save(any(Customer.class))).thenAnswer(i -> i.getArgument(0));

        CustomerResponse response = customerService.updateOnboardingStatus(1L, Customer.OnboardingStatus.APPROVED);

        assertThat(response.getOnboardingStatus()).isEqualTo(Customer.OnboardingStatus.APPROVED);
        assertThat(customer.getOnboardingStatus()).isEqualTo(Customer.OnboardingStatus.APPROVED);
    }

    @Test
    @DisplayName("getAllCustomers with null status delegates to findAll")
    void getAllCustomers_WithoutStatus_DelegatesToFindAll() {
        Customer c1 = new Customer("User One", "user1@example.com", "hash", null, Customer.OnboardingStatus.PENDING, Customer.Role.CUSTOMER);
        Customer c2 = new Customer("User Two", "user2@example.com", "hash", null, Customer.OnboardingStatus.APPROVED, Customer.Role.CUSTOMER);

        when(customerRepository.findAll()).thenReturn(java.util.List.of(c1, c2));

        java.util.List<CustomerResponse> responses = customerService.getAllCustomers(null);

        assertThat(responses).hasSize(2);
        verify(customerRepository).findAll();
        verify(customerRepository, never()).findByOnboardingStatus(any());
    }

    @Test
    @DisplayName("getAllCustomers with status delegates to findByOnboardingStatus")
    void getAllCustomers_WithStatus_DelegatesToFindByOnboardingStatus() {
        Customer c1 = new Customer("User One", "user1@example.com", "hash", null, Customer.OnboardingStatus.PENDING, Customer.Role.CUSTOMER);

        when(customerRepository.findByOnboardingStatus(Customer.OnboardingStatus.PENDING)).thenReturn(java.util.List.of(c1));

        java.util.List<CustomerResponse> responses = customerService.getAllCustomers(Customer.OnboardingStatus.PENDING);

        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).getEmail()).isEqualTo("user1@example.com");
        verify(customerRepository).findByOnboardingStatus(Customer.OnboardingStatus.PENDING);
        verify(customerRepository, never()).findAll();
    }
}

