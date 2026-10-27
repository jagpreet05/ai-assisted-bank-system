package com.bankingsystem.banksystem.controller;

import com.bankingsystem.banksystem.config.PasswordEncoderConfig;
import com.bankingsystem.banksystem.config.SecurityConfig;
import com.bankingsystem.banksystem.dto.TransactionResponse;
import com.bankingsystem.banksystem.entity.Customer;
import com.bankingsystem.banksystem.exception.TransactionNotFoundException;
import com.bankingsystem.banksystem.security.CustomUserDetailsService;
import com.bankingsystem.banksystem.security.JwtAccessDeniedHandler;
import com.bankingsystem.banksystem.security.JwtAuthenticationEntryPoint;
import com.bankingsystem.banksystem.security.JwtAuthenticationFilter;
import com.bankingsystem.banksystem.security.JwtService;
import com.bankingsystem.banksystem.security.UserPrincipal;
import com.bankingsystem.banksystem.service.TransactionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TransactionController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtAuthenticationEntryPoint.class, JwtAccessDeniedHandler.class, PasswordEncoderConfig.class})
class TransactionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TransactionService transactionService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private CustomUserDetailsService userDetailsService;

    private final UserPrincipal customerPrincipal = new UserPrincipal(
            1L, "alice@example.com", "hash", Customer.Role.CUSTOMER, Customer.OnboardingStatus.APPROVED
    );

    @Test
    @DisplayName("GET /api/transactions/me returns 200 OK with paginated transactions")
    void getMyTransactionHistory_Returns200() throws Exception {
        TransactionResponse tx = new TransactionResponse(
                101L,
                "TXN-uuid-1",
                "100000000001",
                "100000000002",
                "100000000002",
                TransactionResponse.Direction.OUTGOING,
                new BigDecimal("75.00"),
                "SUCCESS",
                "Dinner",
                Instant.now()
        );

        Page<TransactionResponse> page = new PageImpl<>(List.of(tx));

        when(transactionService.getTransactionHistory(eq(customerPrincipal), isNull(), eq(0), eq(20)))
                .thenReturn(page);

        mockMvc.perform(get("/api/transactions/me")
                        .with(user(customerPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].transactionId").value(101))
                .andExpect(jsonPath("$.content[0].transactionReference").value("TXN-uuid-1"))
                .andExpect(jsonPath("$.content[0].direction").value("OUTGOING"))
                .andExpect(jsonPath("$.content[0].counterpartyAccountNumber").value("100000000002"))
                .andExpect(jsonPath("$.content[0].amount").value(75.00));
    }

    @Test
    @DisplayName("GET /api/transactions/me returns 401 Unauthorized when unauthenticated")
    void getMyTransactionHistory_Unauthenticated_Returns401() throws Exception {
        mockMvc.perform(get("/api/transactions/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/transactions/{id} returns 200 OK for authorized owner")
    void getTransactionDetails_Success() throws Exception {
        TransactionResponse tx = new TransactionResponse(
                101L,
                "TXN-uuid-1",
                "100000000001",
                "100000000002",
                "100000000002",
                TransactionResponse.Direction.OUTGOING,
                new BigDecimal("75.00"),
                "SUCCESS",
                "Dinner",
                Instant.now()
        );

        when(transactionService.getTransactionDetails(eq("101"), eq(customerPrincipal)))
                .thenReturn(tx);

        mockMvc.perform(get("/api/transactions/101")
                        .with(user(customerPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionId").value(101))
                .andExpect(jsonPath("$.transactionReference").value("TXN-uuid-1"))
                .andExpect(jsonPath("$.amount").value(75.00));
    }

    @Test
    @DisplayName("GET /api/transactions/{id} returns 403 Forbidden when requesting other's transaction")
    void getTransactionDetails_Forbidden() throws Exception {
        when(transactionService.getTransactionDetails(eq("999"), eq(customerPrincipal)))
                .thenThrow(new AccessDeniedException("Access denied: you do not have permission to view this transaction."));

        mockMvc.perform(get("/api/transactions/999")
                        .with(user(customerPrincipal)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").value("Access denied: you do not have permission to view this transaction."));
    }

    @Test
    @DisplayName("GET /api/transactions/{id} returns 404 Not Found when transaction does not exist")
    void getTransactionDetails_NotFound() throws Exception {
        when(transactionService.getTransactionDetails(eq("404"), eq(customerPrincipal)))
                .thenThrow(new TransactionNotFoundException("Transaction not found with identifier: 404"));

        mockMvc.perform(get("/api/transactions/404")
                        .with(user(customerPrincipal)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Transaction not found with identifier: 404"));
    }
}
