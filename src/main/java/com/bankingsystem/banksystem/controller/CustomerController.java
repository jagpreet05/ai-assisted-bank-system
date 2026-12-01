package com.bankingsystem.banksystem.controller;

import com.bankingsystem.banksystem.dto.CustomerRegisterRequest;
import com.bankingsystem.banksystem.dto.CustomerResponse;
import com.bankingsystem.banksystem.dto.CustomerStatusUpdateRequest;
import com.bankingsystem.banksystem.entity.Customer;
import com.bankingsystem.banksystem.security.UserPrincipal;
import com.bankingsystem.banksystem.service.CustomerService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;


/**
 * Controller exposing customer registration, profile retrieval, and administrative onboarding.
 */
@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    /**
     * Public endpoint: registers a new customer with PENDING onboarding status and CUSTOMER role.
     *
     * @param request validated customer registration payload
     * @return 201 Created with CustomerResponse
     */
    @PostMapping("/register")
    public ResponseEntity<CustomerResponse> register(@Valid @RequestBody CustomerRegisterRequest request) {
        CustomerResponse response = customerService.registerCustomer(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Protected endpoint: retrieves the currently authenticated customer's own profile.
     *
     * @param principal authenticated user principal from verified JWT
     * @return 200 OK with CustomerResponse
     */
    @GetMapping("/me")
    public ResponseEntity<CustomerResponse> getCurrentCustomerProfile(@AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to access profile.");
        }
        CustomerResponse response = customerService.getCustomerById(principal.getCustomerId());
        return ResponseEntity.ok(response);
    }

    /**
     * Protected endpoint: retrieves customer details by ID.
     *
     * <p>Enforces strict ownership: regular customers can only view their own profile.
     * Admins can view any profile.
     *
     * @param id target customer ID
     * @param principal authenticated user principal
     * @return 200 OK with CustomerResponse
     */
    @GetMapping("/{id}")
    public ResponseEntity<CustomerResponse> getCustomerById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required.");
        }
        if (principal.getRole() != Customer.Role.ADMIN && !principal.getCustomerId().equals(id)) {
            throw new AccessDeniedException("Access denied: you may only view your own customer profile.");
        }
        CustomerResponse response = customerService.getCustomerById(id);
        return ResponseEntity.ok(response);
    }

    /**
     * Admin-only endpoint: updates a customer's onboarding status (PENDING, APPROVED, REJECTED).
     *
     * <p>Secured with {@code @PreAuthorize("hasRole('ADMIN')")}.
     *
     * @param id customer ID
     * @param request status update payload
     * @return 200 OK with updated CustomerResponse
     */
    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CustomerResponse> updateStatus(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CustomerStatusUpdateRequest request) {
        if (principal != null && principal.getRole() != Customer.Role.ADMIN) {
            throw new AccessDeniedException("Access denied: only administrators may update customer onboarding status.");
        }
        CustomerResponse response = customerService.updateOnboardingStatus(id, request.getStatus());
        return ResponseEntity.ok(response);
    }

    /**
     * Admin-only endpoint: retrieves customers, optionally filtered by onboarding status.
     *
     * @param status optional onboarding status filter (PENDING, APPROVED, REJECTED)
     * @param principal authenticated user principal
     * @return 200 OK with list of CustomerResponse
     */
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<CustomerResponse>> getCustomers(
            @RequestParam(required = false) Customer.OnboardingStatus status,
            @AuthenticationPrincipal UserPrincipal principal) {
        if (principal != null && principal.getRole() != Customer.Role.ADMIN) {
            throw new AccessDeniedException("Access denied: only administrators may list customers.");
        }
        List<CustomerResponse> customers = customerService.getAllCustomers(status);
        return ResponseEntity.ok(customers);
    }
}

