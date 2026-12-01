package com.bankingsystem.banksystem.service;

import com.bankingsystem.banksystem.dto.CustomerRegisterRequest;
import com.bankingsystem.banksystem.dto.CustomerResponse;
import com.bankingsystem.banksystem.entity.Customer;
import com.bankingsystem.banksystem.exception.DuplicateEmailException;
import com.bankingsystem.banksystem.exception.ResourceNotFoundException;
import com.bankingsystem.banksystem.repository.CustomerRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * Service managing customer onboarding, registration, and status workflows.
 */
@Service
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwordEncoder;

    public CustomerService(CustomerRepository customerRepository,
                           PasswordEncoder passwordEncoder) {
        this.customerRepository = customerRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Registers a new customer with PENDING onboarding status, CUSTOMER role, and BCrypt password hash.
     *
     * @param request registration details
     * @return CustomerResponse containing the saved customer without password hash
     * @throws DuplicateEmailException if the normalized email is already registered
     */
    @Transactional
    public CustomerResponse registerCustomer(CustomerRegisterRequest request) {
        String normalizedEmail = normalizeEmail(request.getEmail());

        if (customerRepository.existsByEmail(normalizedEmail)) {
            throw new DuplicateEmailException("A customer with email '" + normalizedEmail + "' already exists.");
        }

        String hashedPassword = passwordEncoder.encode(request.getPassword());

        Customer customer = new Customer(
                request.getFullName().trim(),
                normalizedEmail,
                hashedPassword,
                request.getPhone() != null && !request.getPhone().isBlank() ? request.getPhone().trim() : null,
                Customer.OnboardingStatus.PENDING,
                Customer.Role.CUSTOMER
        );

        Customer saved = customerRepository.save(customer);
        return CustomerResponse.fromEntity(saved);
    }

    /**
     * Updates a customer's onboarding status in the administrative workflow.
     *
     * <p>Secured at the API and Security layer so only users with {@code ROLE_ADMIN} can invoke this.
     *
     * @param customerId ID of the customer to update
     * @param newStatus target onboarding status (PENDING, APPROVED, REJECTED)
     * @return updated CustomerResponse
     * @throws ResourceNotFoundException if the customer does not exist
     */
    @Transactional
    public CustomerResponse updateOnboardingStatus(Long customerId,
                                                  Customer.OnboardingStatus newStatus) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with id: " + customerId));

        customer.setOnboardingStatus(newStatus);
        Customer updated = customerRepository.save(customer);
        return CustomerResponse.fromEntity(updated);
    }

    /**
     * Retrieves customer details by ID.
     *
     * @param customerId ID of the customer
     * @return CustomerResponse without password hash
     * @throws ResourceNotFoundException if customer is not found
     */
    @Transactional(readOnly = true)
    public CustomerResponse getCustomerById(Long customerId) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with id: " + customerId));
        return CustomerResponse.fromEntity(customer);
    }

    /**
     * Lists all customers, optionally filtered by onboarding status.
     * Restricted to administrative workflows.
     *
     * @param status optional filter for onboarding status
     * @return list of matching CustomerResponse objects
     */
    @Transactional(readOnly = true)
    public List<CustomerResponse> getAllCustomers(Customer.OnboardingStatus status) {
        List<Customer> customers;
        if (status != null) {
            customers = customerRepository.findByOnboardingStatus(status);
        } else {
            customers = customerRepository.findAll();
        }
        return customers.stream()
                .map(CustomerResponse::fromEntity)
                .toList();
    }

    /**
     * Internal method to retrieve the managed Customer entity for cross-service operations.
     *
     * @param customerId ID of the customer
     * @return managed Customer entity
     * @throws ResourceNotFoundException if customer is not found
     */
    @Transactional(readOnly = true)
    public Customer getCustomerEntity(Long customerId) {
        return customerRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with id: " + customerId));
    }

    private String normalizeEmail(String rawEmail) {
        if (rawEmail == null) {
            return null;
        }
        return rawEmail.trim().toLowerCase(Locale.ROOT);
    }
}
