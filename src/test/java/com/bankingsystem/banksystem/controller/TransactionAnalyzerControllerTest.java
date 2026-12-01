package com.bankingsystem.banksystem.controller;

import com.bankingsystem.banksystem.analyzer.TransactionCategory;
import com.bankingsystem.banksystem.config.PasswordEncoderConfig;
import com.bankingsystem.banksystem.config.SecurityConfig;
import com.bankingsystem.banksystem.dto.ActivityAlertResponse;
import com.bankingsystem.banksystem.dto.CategorizedTransactionResponse;
import com.bankingsystem.banksystem.dto.SpendingSummaryResponse;
import com.bankingsystem.banksystem.entity.Customer;
import com.bankingsystem.banksystem.security.CustomUserDetailsService;
import com.bankingsystem.banksystem.security.JwtAccessDeniedHandler;
import com.bankingsystem.banksystem.security.JwtAuthenticationEntryPoint;
import com.bankingsystem.banksystem.security.JwtAuthenticationFilter;
import com.bankingsystem.banksystem.security.JwtService;
import com.bankingsystem.banksystem.security.UserPrincipal;
import com.bankingsystem.banksystem.service.TransactionAnalyzerService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * WebMvcTest for {@link TransactionAnalyzerController}.
 *
 * Tests:
 * - 200 OK with valid JWT for summary, transactions, and alerts endpoints
 * - 401 Unauthorized when no JWT is provided
 * - Date range parameter parsing (startDate/endDate)
 * - Category filter parameter parsing
 * - Invalid date range → 400 (via GlobalExceptionHandler)
 * - Pagination parameter handling
 */
@WebMvcTest(TransactionAnalyzerController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtAuthenticationEntryPoint.class,
        JwtAccessDeniedHandler.class, PasswordEncoderConfig.class})
class TransactionAnalyzerControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TransactionAnalyzerService analyzerService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private CustomUserDetailsService userDetailsService;

    private final UserPrincipal customerPrincipal = new UserPrincipal(
            1L, "alice@example.com", "hash", Customer.Role.CUSTOMER, Customer.OnboardingStatus.APPROVED
    );

    // =========================================================================
    // GET /api/analyzer/summary
    // =========================================================================

    @Test
    @DisplayName("GET /api/analyzer/summary without auth → 401 Unauthorized")
    void summary_NoAuth_Returns401() throws Exception {
        mockMvc.perform(get("/api/analyzer/summary"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/analyzer/summary with valid auth → 200 OK")
    void summary_WithAuth_Returns200() throws Exception {
        SpendingSummaryResponse response = new SpendingSummaryResponse(
                new BigDecimal("1000.00"), new BigDecimal("500.00"),
                2L, Map.of(), Map.of(), null, null
        );
        when(analyzerService.getSpendingSummary(any(), isNull(), isNull())).thenReturn(response);

        mockMvc.perform(get("/api/analyzer/summary")
                        .with(user(customerPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalIncoming").value(1000.00))
                .andExpect(jsonPath("$.totalOutgoing").value(500.00))
                .andExpect(jsonPath("$.transactionCount").value(2));
    }

    @Test
    @DisplayName("GET /api/analyzer/summary with date params → 200 OK")
    void summary_WithDateParams_Returns200() throws Exception {
        SpendingSummaryResponse response = new SpendingSummaryResponse(
                BigDecimal.ZERO, BigDecimal.ZERO, 0L, Map.of(), Map.of(),
                "2024-01-01", "2024-01-31"
        );
        when(analyzerService.getSpendingSummary(any(), any(), any())).thenReturn(response);

        mockMvc.perform(get("/api/analyzer/summary")
                        .param("startDate", "2024-01-01")
                        .param("endDate", "2024-01-31")
                        .with(user(customerPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startDate").value("2024-01-01"))
                .andExpect(jsonPath("$.endDate").value("2024-01-31"));
    }

    @Test
    @DisplayName("GET /api/analyzer/summary with invalid date range → 400 Bad Request")
    void summary_InvalidDateRange_Returns400() throws Exception {
        when(analyzerService.getSpendingSummary(any(), any(), any()))
                .thenThrow(new IllegalArgumentException("startDate must not be after endDate"));

        mockMvc.perform(get("/api/analyzer/summary")
                        .param("startDate", "2024-06-01")
                        .param("endDate", "2024-01-01")
                        .with(user(customerPrincipal)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/analyzer/summary on IllegalStateException → 500 without leaking internal message")
    void summary_IllegalState_Returns500GenericMessage() throws Exception {
        when(analyzerService.getSpendingSummary(any(), any(), any()))
                .thenThrow(new IllegalStateException("internal secret diagnostic detail"));

        mockMvc.perform(get("/api/analyzer/summary")
                        .with(user(customerPrincipal)))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.message").value("An unexpected internal error occurred. Please contact support."));
    }

    // =========================================================================
    // GET /api/analyzer/transactions
    // =========================================================================

    @Test
    @DisplayName("GET /api/analyzer/transactions without auth → 401 Unauthorized")
    void categorizedTransactions_NoAuth_Returns401() throws Exception {
        mockMvc.perform(get("/api/analyzer/transactions"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/analyzer/transactions with valid auth → 200 OK")
    void categorizedTransactions_WithAuth_Returns200() throws Exception {
        CategorizedTransactionResponse item = new CategorizedTransactionResponse(
                1L, "TXN-abc", "TRANSFER", TransactionCategory.FOOD,
                new BigDecimal("200.00"), "OUTGOING",
                "100000000001", "100000000002",
                "food delivery", "SUCCESS", Instant.now()
        );
        when(analyzerService.getCategorizedTransactions(any(), any(), any(), any(), any(int.class), any(int.class)))
                .thenReturn(new PageImpl<>(List.of(item)));

        mockMvc.perform(get("/api/analyzer/transactions")
                        .with(user(customerPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].category").value("FOOD"))
                .andExpect(jsonPath("$.content[0].transactionReference").value("TXN-abc"));
    }

    @Test
    @DisplayName("GET /api/analyzer/transactions with category filter → 200 OK")
    void categorizedTransactions_WithCategoryFilter_Returns200() throws Exception {
        when(analyzerService.getCategorizedTransactions(any(), any(), any(), any(), any(int.class), any(int.class)))
                .thenReturn(Page.empty());

        mockMvc.perform(get("/api/analyzer/transactions")
                        .param("category", "SHOPPING")
                        .with(user(customerPrincipal)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /api/analyzer/transactions with pagination params → 200 OK")
    void categorizedTransactions_WithPagination_Returns200() throws Exception {
        when(analyzerService.getCategorizedTransactions(any(), any(), any(), any(), any(int.class), any(int.class)))
                .thenReturn(Page.empty());

        mockMvc.perform(get("/api/analyzer/transactions")
                        .param("page", "1")
                        .param("size", "10")
                        .with(user(customerPrincipal)))
                .andExpect(status().isOk());
    }

    // =========================================================================
    // GET /api/analyzer/alerts
    // =========================================================================

    @Test
    @DisplayName("GET /api/analyzer/alerts without auth → 401 Unauthorized")
    void alerts_NoAuth_Returns401() throws Exception {
        mockMvc.perform(get("/api/analyzer/alerts"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/analyzer/alerts with valid auth returns list → 200 OK")
    void alerts_WithAuth_Returns200() throws Exception {
        ActivityAlertResponse alert = new ActivityAlertResponse(
                "LARGE_TRANSACTION",
                "Transfer of ₹75000 exceeds threshold",
                "TXN-abc",
                new BigDecimal("75000.00"),
                Instant.now()
        );
        when(analyzerService.getActivityAlerts(any())).thenReturn(List.of(alert));

        mockMvc.perform(get("/api/analyzer/alerts")
                        .with(user(customerPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].rule").value("LARGE_TRANSACTION"))
                .andExpect(jsonPath("$[0].transactionReference").value("TXN-abc"));
    }

    @Test
    @DisplayName("GET /api/analyzer/alerts with no unusual activity returns empty list → 200 OK")
    void alerts_NoActivity_ReturnsEmptyList() throws Exception {
        when(analyzerService.getActivityAlerts(any())).thenReturn(List.of());

        mockMvc.perform(get("/api/analyzer/alerts")
                        .with(user(customerPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }
}
