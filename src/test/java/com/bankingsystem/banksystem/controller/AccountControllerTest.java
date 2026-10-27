package com.bankingsystem.banksystem.controller;

import com.bankingsystem.banksystem.config.PasswordEncoderConfig;
import com.bankingsystem.banksystem.config.SecurityConfig;
import com.bankingsystem.banksystem.dto.AccountCreateRequest;
import com.bankingsystem.banksystem.dto.AccountResponse;
import com.bankingsystem.banksystem.dto.DepositRequest;
import com.bankingsystem.banksystem.dto.DepositResponse;
import com.bankingsystem.banksystem.entity.Account;
import com.bankingsystem.banksystem.entity.Customer;
import com.bankingsystem.banksystem.security.CustomUserDetailsService;
import com.bankingsystem.banksystem.security.JwtAccessDeniedHandler;
import com.bankingsystem.banksystem.security.JwtAuthenticationEntryPoint;
import com.bankingsystem.banksystem.security.JwtAuthenticationFilter;
import com.bankingsystem.banksystem.security.JwtService;
import com.bankingsystem.banksystem.security.UserPrincipal;
import com.bankingsystem.banksystem.service.AccountService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AccountController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtAuthenticationEntryPoint.class, JwtAccessDeniedHandler.class, PasswordEncoderConfig.class})
class AccountControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AccountService accountService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private CustomUserDetailsService userDetailsService;

    private final UserPrincipal customerPrincipal = new UserPrincipal(
            1L, "diana@example.com", "hash", Customer.Role.CUSTOMER, Customer.OnboardingStatus.APPROVED
    );

    private final UserPrincipal adminPrincipal = new UserPrincipal(
            99L, "admin@bank.com", "hash", Customer.Role.ADMIN, Customer.OnboardingStatus.APPROVED
    );

    @Test
    @DisplayName("POST /api/accounts returns 201 Created with ₹1,000 welcome credit for authenticated customer")
    void createAccount_Returns201Created() throws Exception {
        AccountCreateRequest request = new AccountCreateRequest(1L, Account.AccountType.SAVINGS);

        AccountResponse response = new AccountResponse(
                10L,
                1L,
                "101234567890",
                Account.AccountType.SAVINGS,
                new BigDecimal("1000.00"),
                Account.AccountStatus.ACTIVE,
                Instant.now(),
                Instant.now()
        );

        when(accountService.createAccount(any(AccountCreateRequest.class), any(UserPrincipal.class))).thenReturn(response);

        mockMvc.perform(post("/api/accounts")
                        .with(user(customerPrincipal))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accountId").value(10))
                .andExpect(jsonPath("$.accountNumber").value("101234567890"))
                .andExpect(jsonPath("$.balance").value(1000.00))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.accountType").value("SAVINGS"));
    }

    @Test
    @DisplayName("GET /api/accounts/me returns current user accounts")
    void getMyAccounts_Returns200() throws Exception {
        AccountResponse acc = new AccountResponse(
                10L, 1L, "101234567890", Account.AccountType.SAVINGS,
                new BigDecimal("1000.00"), Account.AccountStatus.ACTIVE, Instant.now(), Instant.now()
        );

        when(accountService.getAccountsByCustomerId(eq(1L), any(UserPrincipal.class)))
                .thenReturn(List.of(acc));

        mockMvc.perform(get("/api/accounts/me")
                        .with(user(customerPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].accountNumber").value("101234567890"));
    }

    @Test
    @DisplayName("GET /api/accounts/customer/{id} returns 403 Forbidden when requesting other customer's accounts")
    void getAccountsByCustomerId_ForbiddenForOther() throws Exception {
        when(accountService.getAccountsByCustomerId(eq(2L), any(UserPrincipal.class)))
                .thenThrow(new AccessDeniedException("Access denied: you may only view your own accounts."));

        mockMvc.perform(get("/api/accounts/customer/2")
                        .with(user(customerPrincipal)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").value("Access denied: you may only view your own accounts."));
    }

    @Test
    @DisplayName("GET /api/accounts/{accountNumber} returns 403 Forbidden when requesting other customer's account")
    void getAccountByAccountNumber_ForbiddenForOther() throws Exception {
        when(accountService.getAccountByAccountNumber(eq("109999999999"), any(UserPrincipal.class)))
                .thenThrow(new AccessDeniedException("Access denied: you may only view your own account."));

        mockMvc.perform(get("/api/accounts/109999999999")
                        .with(user(customerPrincipal)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").value("Access denied: you may only view your own account."));
    }

    @Test
    @DisplayName("GET /api/accounts/{accountNumber} returns 200 OK for own account")
    void getAccountByAccountNumber_SuccessForOwner() throws Exception {
        AccountResponse response = new AccountResponse(
                10L, 1L, "101234567890", Account.AccountType.SAVINGS,
                new BigDecimal("1000.00"), Account.AccountStatus.ACTIVE, Instant.now(), Instant.now()
        );

        when(accountService.getAccountByAccountNumber(eq("101234567890"), any(UserPrincipal.class)))
                .thenReturn(response);

        mockMvc.perform(get("/api/accounts/101234567890")
                        .with(user(customerPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountNumber").value("101234567890"));
    }

    // =========================================================================
    // ADMIN Deposit Tests
    // =========================================================================

    @Test
    @DisplayName("POST /api/accounts/{accountNumber}/deposit succeeds for ADMIN, returns 200 OK")
    void deposit_SucceedsForAdmin() throws Exception {
        DepositRequest request = new DepositRequest(new BigDecimal("500.00"), "Admin credit");

        DepositResponse response = new DepositResponse(
                "DEP-12345678-uuid",
                "109089141190",
                new BigDecimal("500.00"),
                new BigDecimal("1500.00"),
                Instant.now()
        );

        when(accountService.deposit(eq("109089141190"), any(DepositRequest.class), any(UserPrincipal.class)))
                .thenReturn(response);

        mockMvc.perform(post("/api/accounts/109089141190/deposit")
                        .with(user(adminPrincipal))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionReference").value("DEP-12345678-uuid"))
                .andExpect(jsonPath("$.accountNumber").value("109089141190"))
                .andExpect(jsonPath("$.depositedAmount").value(500.00))
                .andExpect(jsonPath("$.updatedBalance").value(1500.00));
    }

    @Test
    @DisplayName("POST /api/accounts/{accountNumber}/deposit returns 403 Forbidden for CUSTOMER role")
    void deposit_ForbiddenForCustomer() throws Exception {
        DepositRequest request = new DepositRequest(new BigDecimal("500.00"), "Self credit");

        mockMvc.perform(post("/api/accounts/109089141190/deposit")
                        .with(user(customerPrincipal))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("POST /api/accounts/{accountNumber}/deposit returns 401 Unauthorized when unauthenticated")
    void deposit_UnauthorizedForUnauthenticated() throws Exception {
        DepositRequest request = new DepositRequest(new BigDecimal("500.00"), "Anonymous credit");

        mockMvc.perform(post("/api/accounts/109089141190/deposit")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /api/accounts/{accountNumber}/deposit returns 400 Bad Request for negative amount")
    void deposit_BadRequestForNegativeAmount() throws Exception {
        DepositRequest request = new DepositRequest(new BigDecimal("-10.00"), "Negative");

        mockMvc.perform(post("/api/accounts/109089141190/deposit")
                        .with(user(adminPrincipal))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.amount").exists());
    }
}
