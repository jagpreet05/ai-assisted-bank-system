package com.bankingsystem.banksystem.controller;

import com.bankingsystem.banksystem.dto.CustomerRegisterRequest;
import com.bankingsystem.banksystem.dto.CustomerResponse;
import com.bankingsystem.banksystem.dto.CustomerStatusUpdateRequest;
import com.bankingsystem.banksystem.entity.Customer;
import com.bankingsystem.banksystem.exception.DuplicateEmailException;
import com.bankingsystem.banksystem.security.CustomUserDetailsService;
import com.bankingsystem.banksystem.security.JwtService;
import com.bankingsystem.banksystem.security.UserPrincipal;
import com.bankingsystem.banksystem.service.CustomerService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bankingsystem.banksystem.config.PasswordEncoderConfig;
import com.bankingsystem.banksystem.config.SecurityConfig;
import com.bankingsystem.banksystem.security.JwtAccessDeniedHandler;
import com.bankingsystem.banksystem.security.JwtAuthenticationEntryPoint;
import com.bankingsystem.banksystem.security.JwtAuthenticationFilter;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;

@WebMvcTest(CustomerController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtAuthenticationEntryPoint.class, JwtAccessDeniedHandler.class, PasswordEncoderConfig.class})
class CustomerControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private CustomerService customerService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private CustomUserDetailsService userDetailsService;

    private final UserPrincipal customerPrincipal = new UserPrincipal(
            1L, "emma@example.com", "hash", Customer.Role.CUSTOMER, Customer.OnboardingStatus.APPROVED
    );

    private final UserPrincipal adminPrincipal = new UserPrincipal(
            99L, "admin@bank.com", "hash", Customer.Role.ADMIN, Customer.OnboardingStatus.APPROVED
    );

    @Test
    @DisplayName("POST /api/customers/register is public and returns 201 Created without password")
    void register_Returns201Created() throws Exception {
        CustomerRegisterRequest request = new CustomerRegisterRequest(
                "Emma Watson",
                "emma@example.com",
                "Password123!",
                "1234567890"
        );

        CustomerResponse response = new CustomerResponse(
                1L,
                "Emma Watson",
                "emma@example.com",
                "1234567890",
                Customer.OnboardingStatus.PENDING,
                Customer.Role.CUSTOMER,
                Instant.now(),
                Instant.now()
        );

        when(customerService.registerCustomer(any(CustomerRegisterRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/customers/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerId").value(1))
                .andExpect(jsonPath("$.fullName").value("Emma Watson"))
                .andExpect(jsonPath("$.email").value("emma@example.com"))
                .andExpect(jsonPath("$.onboardingStatus").value("PENDING"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    @DisplayName("POST /api/customers/register returns 400 Bad Request on invalid email")
    void register_Returns400OnInvalidEmail() throws Exception {
        CustomerRegisterRequest request = new CustomerRegisterRequest(
                "Emma Watson",
                "not-an-email",
                "Password123!",
                "1234567890"
        );

        mockMvc.perform(post("/api/customers/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.email").exists());
    }

    @Test
    @DisplayName("POST /api/customers/register returns 409 Conflict on duplicate email")
    void register_Returns409OnDuplicateEmail() throws Exception {
        CustomerRegisterRequest request = new CustomerRegisterRequest(
                "Emma Watson",
                "emma@example.com",
                "Password123!",
                "1234567890"
        );

        when(customerService.registerCustomer(any(CustomerRegisterRequest.class)))
                .thenThrow(new DuplicateEmailException("A customer with email 'emma@example.com' already exists."));

        mockMvc.perform(post("/api/customers/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("GET /api/customers/me returns current user profile when authenticated")
    void getCurrentCustomerProfile_Returns200() throws Exception {
        CustomerResponse response = new CustomerResponse(
                1L, "Emma Watson", "emma@example.com", "1234567890",
                Customer.OnboardingStatus.APPROVED, Customer.Role.CUSTOMER, Instant.now(), Instant.now()
        );

        when(customerService.getCustomerById(1L)).thenReturn(response);

        mockMvc.perform(get("/api/customers/me")
                        .with(user(customerPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerId").value(1))
                .andExpect(jsonPath("$.email").value("emma@example.com"));
    }

    @Test
    @DisplayName("GET /api/customers/{id} allows viewing own profile")
    void getCustomerById_OwnProfile_Returns200() throws Exception {
        CustomerResponse response = new CustomerResponse(
                1L, "Emma Watson", "emma@example.com", "1234567890",
                Customer.OnboardingStatus.APPROVED, Customer.Role.CUSTOMER, Instant.now(), Instant.now()
        );

        when(customerService.getCustomerById(1L)).thenReturn(response);

        mockMvc.perform(get("/api/customers/1")
                        .with(user(customerPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerId").value(1));
    }

    @Test
    @DisplayName("GET /api/customers/{id} returns 403 Forbidden when customer views other profile")
    void getCustomerById_OtherProfile_Returns403() throws Exception {
        mockMvc.perform(get("/api/customers/2")
                        .with(user(customerPrincipal)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").value("Access denied: you may only view your own customer profile."));
    }

    @Test
    @DisplayName("GET /api/customers/{id} allows ADMIN to view any customer profile")
    void getCustomerById_AdminAllowed_Returns200() throws Exception {
        CustomerResponse response = new CustomerResponse(
                2L, "Other User", "other@example.com", null,
                Customer.OnboardingStatus.APPROVED, Customer.Role.CUSTOMER, Instant.now(), Instant.now()
        );

        when(customerService.getCustomerById(2L)).thenReturn(response);

        mockMvc.perform(get("/api/customers/2")
                        .with(user(adminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerId").value(2));
    }

    @Test
    @DisplayName("PATCH /api/customers/{id}/status returns 200 OK for ADMIN")
    void updateStatus_AdminAllowed_Returns200() throws Exception {
        CustomerStatusUpdateRequest request = new CustomerStatusUpdateRequest(Customer.OnboardingStatus.APPROVED);

        CustomerResponse response = new CustomerResponse(
                2L, "Other User", "other@example.com", null,
                Customer.OnboardingStatus.APPROVED, Customer.Role.CUSTOMER, Instant.now(), Instant.now()
        );

        when(customerService.updateOnboardingStatus(eq(2L), eq(Customer.OnboardingStatus.APPROVED)))
                .thenReturn(response);

        mockMvc.perform(patch("/api/customers/2/status")
                        .with(user(adminPrincipal))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.onboardingStatus").value("APPROVED"));
    }

    @Test
    @DisplayName("PATCH /api/customers/{id}/status returns 403 Forbidden for regular CUSTOMER")
    void updateStatus_CustomerForbidden_Returns403() throws Exception {
        CustomerStatusUpdateRequest request = new CustomerStatusUpdateRequest(Customer.OnboardingStatus.APPROVED);

        mockMvc.perform(patch("/api/customers/2/status")
                        .with(user(customerPrincipal))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("GET /api/customers returns 200 OK with list of customers for ADMIN")
    void getCustomers_AdminAllowed_Returns200() throws Exception {
        CustomerResponse c1 = new CustomerResponse(
                1L, "Emma Watson", "emma@example.com", "1234567890",
                Customer.OnboardingStatus.PENDING, Customer.Role.CUSTOMER, Instant.now(), Instant.now()
        );
        CustomerResponse c2 = new CustomerResponse(
                2L, "John Doe", "john@example.com", "9876543210",
                Customer.OnboardingStatus.APPROVED, Customer.Role.CUSTOMER, Instant.now(), Instant.now()
        );

        when(customerService.getAllCustomers(null)).thenReturn(java.util.List.of(c1, c2));

        mockMvc.perform(get("/api/customers")
                        .with(user(adminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].customerId").value(1))
                .andExpect(jsonPath("$[1].customerId").value(2));
    }

    @Test
    @DisplayName("GET /api/customers returns 403 Forbidden for regular CUSTOMER")
    void getCustomers_CustomerForbidden_Returns403() throws Exception {
        mockMvc.perform(get("/api/customers")
                        .with(user(customerPrincipal)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }
}

