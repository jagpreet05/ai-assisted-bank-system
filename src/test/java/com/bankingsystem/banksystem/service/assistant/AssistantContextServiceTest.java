package com.bankingsystem.banksystem.service.assistant;

import com.bankingsystem.banksystem.analyzer.TransactionCategory;
import com.bankingsystem.banksystem.dto.ActivityAlertResponse;
import com.bankingsystem.banksystem.dto.SpendingSummaryResponse;
import com.bankingsystem.banksystem.entity.Account;
import com.bankingsystem.banksystem.entity.Customer;
import com.bankingsystem.banksystem.repository.AccountRepository;
import com.bankingsystem.banksystem.security.UserPrincipal;
import com.bankingsystem.banksystem.service.TransactionAnalyzerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AssistantContextServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransactionAnalyzerService transactionAnalyzerService;

    private AssistantContextService contextService;
    private UserPrincipal principal;
    private Customer customer;

    @BeforeEach
    void setUp() {
        contextService = new AssistantContextService(accountRepository, transactionAnalyzerService);

        customer = new Customer("Alice Smith", "alice@example.com", "hash", "1234567890",
                Customer.OnboardingStatus.APPROVED, Customer.Role.CUSTOMER);
        customer.setCustomerId(1L);
        principal = UserPrincipal.fromEntity(customer);
    }

    @Test
    @DisplayName("queryRequiresCustomerContext correctly detects account/spending questions")
    void queryRequiresCustomerContext_Detection() {
        assertThat(contextService.queryRequiresCustomerContext("What is my account balance?")).isTrue();
        assertThat(contextService.queryRequiresCustomerContext("How much have I spent on food?")).isTrue();
        assertThat(contextService.queryRequiresCustomerContext("Are there any alerts on my account?")).isTrue();
        assertThat(contextService.queryRequiresCustomerContext("Show me my spending summary")).isTrue();

        assertThat(contextService.queryRequiresCustomerContext("What are your branch opening hours?")).isFalse();
        assertThat(contextService.queryRequiresCustomerContext("Can you explain how a savings account works?")).isTrue(); // contains account
        assertThat(contextService.queryRequiresCustomerContext("Explain what inflation is")).isFalse();
    }

    @Test
    @DisplayName("buildSafeContext fetches accounts strictly for the authenticated principal ID")
    void buildSafeContext_FetchesPrincipalAccountsOnly() {
        Account acc = new Account(customer, "100000000001", Account.AccountType.SAVINGS,
                new BigDecimal("1500.00"), Account.AccountStatus.ACTIVE);
        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of(acc));

        String context = contextService.buildSafeContext(principal, "What is my account balance?");

        verify(accountRepository).findByCustomerCustomerId(1L);
        verify(accountRepository, never()).findByCustomerCustomerId(2L);
        assertThat(context).contains("100000000001");
        assertThat(context).contains("SAVINGS");
        assertThat(context).contains("₹1500.00");
    }

    @Test
    @DisplayName("buildSafeContext includes spending breakdown when spending is asked")
    void buildSafeContext_IncludesSpendingWhenAsked() {
        Account acc = new Account(customer, "100000000001", Account.AccountType.SAVINGS,
                new BigDecimal("1500.00"), Account.AccountStatus.ACTIVE);
        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of(acc));

        SpendingSummaryResponse summary = new SpendingSummaryResponse(
                new BigDecimal("1000.00"),
                new BigDecimal("450.00"),
                3L,
                Map.of(TransactionCategory.FOOD, new BigDecimal("450.00")),
                Map.of(),
                "2026-10-01",
                "2026-10-31"
        );
        when(transactionAnalyzerService.getSpendingSummary(eq(principal), isNull(), isNull())).thenReturn(summary);

        String context = contextService.buildSafeContext(principal, "How much did I spend this month?");

        assertThat(context).contains("Total Outgoing Spending: ₹450.00");
        assertThat(context).contains("FOOD=450.00");
    }

    @Test
    @DisplayName("buildSafeContext includes alerts when asked")
    void buildSafeContext_IncludesAlertsWhenAsked() {
        Account acc = new Account(customer, "100000000001", Account.AccountType.SAVINGS,
                new BigDecimal("1500.00"), Account.AccountStatus.ACTIVE);
        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of(acc));

        ActivityAlertResponse alert = new ActivityAlertResponse(
                "LARGE_TRANSACTION",
                "Outgoing transfer of ₹60,000.00 exceeds review threshold",
                "TXN-large",
                new BigDecimal("60000.00"),
                Instant.now()
        );
        when(transactionAnalyzerService.getActivityAlerts(principal)).thenReturn(List.of(alert));

        String context = contextService.buildSafeContext(principal, "Are there any unusual activity alerts?");

        assertThat(context).contains("[LARGE_TRANSACTION]");
        assertThat(context).contains("exceeds review threshold");
    }

    @Test
    @DisplayName("buildSafeContext returns safe message when customer has no accounts")
    void buildSafeContext_NoAccounts_ReturnsZeroAccounts() {
        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of());

        String context = contextService.buildSafeContext(principal, "What is my balance?");

        assertThat(context).contains("0 active bank accounts");
    }

    @Test
    @DisplayName("buildSafeContext returns empty string for null principal or non-context query")
    void buildSafeContext_NullOrUnrelated_ReturnsEmpty() {
        assertThat(contextService.buildSafeContext(null, "balance")).isEmpty();
        assertThat(contextService.buildSafeContext(principal, "What is compound interest?")).isEmpty();
    }
}
