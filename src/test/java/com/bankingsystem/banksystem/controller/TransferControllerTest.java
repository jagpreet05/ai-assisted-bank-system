package com.bankingsystem.banksystem.controller;

import com.bankingsystem.banksystem.config.PasswordEncoderConfig;
import com.bankingsystem.banksystem.config.SecurityConfig;
import com.bankingsystem.banksystem.dto.TransferRequest;
import com.bankingsystem.banksystem.dto.TransferResponse;
import com.bankingsystem.banksystem.entity.Customer;
import com.bankingsystem.banksystem.exception.AccountNotEligibleException;
import com.bankingsystem.banksystem.exception.InsufficientFundsException;
import com.bankingsystem.banksystem.exception.InvalidTransferException;
import com.bankingsystem.banksystem.security.CustomUserDetailsService;
import com.bankingsystem.banksystem.security.JwtAccessDeniedHandler;
import com.bankingsystem.banksystem.security.JwtAuthenticationEntryPoint;
import com.bankingsystem.banksystem.security.JwtAuthenticationFilter;
import com.bankingsystem.banksystem.security.JwtService;
import com.bankingsystem.banksystem.security.UserPrincipal;
import com.bankingsystem.banksystem.service.TransferService;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TransferController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtAuthenticationEntryPoint.class, JwtAccessDeniedHandler.class, PasswordEncoderConfig.class})
class TransferControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private TransferService transferService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private CustomUserDetailsService userDetailsService;

    private final UserPrincipal customerPrincipal = new UserPrincipal(
            1L, "alice@example.com", "hash", Customer.Role.CUSTOMER, Customer.OnboardingStatus.APPROVED
    );

    @Test
    @DisplayName("POST /api/transfers returns 201 Created on successful transfer")
    void executeTransfer_Returns201Created() throws Exception {
        TransferRequest request = new TransferRequest("100000000002", new BigDecimal("150.00"), "Rent");

        TransferResponse response = new TransferResponse(
                101L,
                "TXN-uuid-1234",
                "100000000001",
                "100000000002",
                new BigDecimal("150.00"),
                "SUCCESS",
                "Rent",
                Instant.now()
        );

        when(transferService.transfer(any(TransferRequest.class), any(UserPrincipal.class))).thenReturn(response);

        mockMvc.perform(post("/api/transfers")
                        .with(user(customerPrincipal))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.transactionId").value(101))
                .andExpect(jsonPath("$.transactionReference").value("TXN-uuid-1234"))
                .andExpect(jsonPath("$.sourceAccountNumber").value("100000000001"))
                .andExpect(jsonPath("$.destinationAccountNumber").value("100000000002"))
                .andExpect(jsonPath("$.amount").value(150.00))
                .andExpect(jsonPath("$.status").value("SUCCESS"));
    }

    @Test
    @DisplayName("POST /api/transfers returns 401 Unauthorized when unauthenticated")
    void executeTransfer_Unauthenticated_Returns401() throws Exception {
        TransferRequest request = new TransferRequest("100000000002", new BigDecimal("50.00"), "Test");

        mockMvc.perform(post("/api/transfers")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /api/transfers returns 400 Bad Request when amount is missing or negative")
    void executeTransfer_InvalidPayload_Returns400() throws Exception {
        TransferRequest request = new TransferRequest("100000000002", new BigDecimal("-10.00"), "Negative");

        mockMvc.perform(post("/api/transfers")
                        .with(user(customerPrincipal))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.amount").exists());
    }

    @Test
    @DisplayName("POST /api/transfers returns 400 Bad Request on InsufficientFundsException")
    void executeTransfer_InsufficientFunds_Returns400() throws Exception {
        TransferRequest request = new TransferRequest("100000000002", new BigDecimal("5000.00"), "Overdraft");

        when(transferService.transfer(any(TransferRequest.class), any(UserPrincipal.class)))
                .thenThrow(new InsufficientFundsException("Insufficient funds. Current balance: 50.00"));

        mockMvc.perform(post("/api/transfers")
                        .with(user(customerPrincipal))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Insufficient funds. Current balance: 50.00"));
    }

    @Test
    @DisplayName("POST /api/transfers returns 400 Bad Request on InvalidTransferException")
    void executeTransfer_InvalidTransfer_Returns400() throws Exception {
        TransferRequest request = new TransferRequest("100000000001", new BigDecimal("50.00"), "Self");

        when(transferService.transfer(any(TransferRequest.class), any(UserPrincipal.class)))
                .thenThrow(new InvalidTransferException("Cannot transfer funds to the same account."));

        mockMvc.perform(post("/api/transfers")
                        .with(user(customerPrincipal))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Cannot transfer funds to the same account."));
    }

    @Test
    @DisplayName("POST /api/transfers returns 400 Bad Request on AccountNotEligibleException")
    void executeTransfer_AccountNotEligible_Returns400() throws Exception {
        TransferRequest request = new TransferRequest("100000000002", new BigDecimal("50.00"), "To frozen");

        when(transferService.transfer(any(TransferRequest.class), any(UserPrincipal.class)))
                .thenThrow(new AccountNotEligibleException("Recipient account is not active."));

        mockMvc.perform(post("/api/transfers")
                        .with(user(customerPrincipal))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Recipient account is not active."));
    }

    @Test
    @DisplayName("POST /api/transfers returns 403 Forbidden when trying to transfer from other customer's account")
    void executeTransfer_AccessDenied_Returns403() throws Exception {
        TransferRequest request = new TransferRequest("100000000002", "100000000003", new BigDecimal("50.00"), "Fraud");

        when(transferService.transfer(any(TransferRequest.class), any(UserPrincipal.class)))
                .thenThrow(new AccessDeniedException("Access denied: you do not own the source account specified."));

        mockMvc.perform(post("/api/transfers")
                        .with(user(customerPrincipal))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").value("Access denied: you do not own the source account specified."));
    }
}
