package com.bankingsystem.banksystem.service;

import com.bankingsystem.banksystem.analyzer.TransactionCategorizer;
import com.bankingsystem.banksystem.analyzer.TransactionCategory;
import com.bankingsystem.banksystem.analyzer.UnusualActivityDetector;
import com.bankingsystem.banksystem.dto.ActivityAlertResponse;
import com.bankingsystem.banksystem.dto.CategorizedTransactionResponse;
import com.bankingsystem.banksystem.dto.SpendingSummaryResponse;
import com.bankingsystem.banksystem.entity.Account;
import com.bankingsystem.banksystem.entity.Customer;
import com.bankingsystem.banksystem.entity.Transaction;
import com.bankingsystem.banksystem.repository.AccountRepository;
import com.bankingsystem.banksystem.repository.TransactionRepository;
import com.bankingsystem.banksystem.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link TransactionAnalyzerService}.
 *
 * Tests cover:
 * - Spending summary incoming/outgoing accounting semantics
 * - DEPOSIT and WELCOME_BONUS counted as INCOME (not spending)
 * - Date range filtering and invalid date range validation
 * - Empty account / empty transaction handling
 * - Customer ownership (unauthenticated access → AccessDeniedException)
 * - Categorized transaction pagination and category filters
 * - Unusual-activity alert delegation
 */
@ExtendWith(MockitoExtension.class)
class TransactionAnalyzerServiceTest {

    @Mock
    private TransactionRepository transactionRepository;
    @Mock
    private AccountRepository accountRepository;

    private TransactionCategorizer categorizer;
    private UnusualActivityDetector detector;
    private TransactionAnalyzerService service;

    private Customer customer;
    private Account account;
    private UserPrincipal principal;

    @BeforeEach
    void setUp() {
        categorizer = new TransactionCategorizer();
        detector = new UnusualActivityDetector(
                new BigDecimal("50000"), 5, 60L);
        service = new TransactionAnalyzerService(
                transactionRepository, accountRepository, categorizer, detector);

        customer = new Customer("Test User", "test@bank.com", "hash", "1234567890", Customer.OnboardingStatus.APPROVED, Customer.Role.CUSTOMER);
        customer.setCustomerId(1L);

        account = new Account(customer, "100000000001", Account.AccountType.SAVINGS, new BigDecimal("1000.00"), Account.AccountStatus.ACTIVE);
        account.setAccountId(10L);

        principal = UserPrincipal.fromEntity(customer);
    }

    // =========================================================================
    // Authentication guard
    // =========================================================================

    @Test
    @DisplayName("getSpendingSummary with null principal throws AccessDeniedException")
    void spendingSummary_NullPrincipal_ThrowsAccessDenied() {
        assertThatThrownBy(() -> service.getSpendingSummary(null, null, null))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("getCategorizedTransactions with null principal throws AccessDeniedException")
    void categorizedTransactions_NullPrincipal_ThrowsAccessDenied() {
        assertThatThrownBy(() -> service.getCategorizedTransactions(null, null, null, null, 0, 20))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("getActivityAlerts with null principal throws AccessDeniedException")
    void activityAlerts_NullPrincipal_ThrowsAccessDenied() {
        assertThatThrownBy(() -> service.getActivityAlerts(null))
                .isInstanceOf(AccessDeniedException.class);
    }

    // =========================================================================
    // Empty account / empty transaction handling
    // =========================================================================

    @Test
    @DisplayName("Spending summary returns zeros when customer has no accounts")
    void spendingSummary_NoAccounts_ReturnsZeros() {
        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of());
        SpendingSummaryResponse response = service.getSpendingSummary(principal, null, null);
        assertThat(response.getTotalIncoming()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(response.getTotalOutgoing()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(response.getTransactionCount()).isZero();
    }

    @Test
    @DisplayName("Categorized transactions returns empty page when customer has no accounts")
    void categorizedTransactions_NoAccounts_ReturnsEmptyPage() {
        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of());
        Page<CategorizedTransactionResponse> result =
                service.getCategorizedTransactions(principal, null, null, null, 0, 20);
        assertThat(result.isEmpty()).isTrue();
    }

    @Test
    @DisplayName("Activity alerts returns empty list when customer has no accounts")
    void activityAlerts_NoAccounts_ReturnsEmptyList() {
        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of());
        assertThat(service.getActivityAlerts(principal)).isEmpty();
    }

    // =========================================================================
    // Date range validation
    // =========================================================================

    @Test
    @DisplayName("startDate after endDate throws IllegalArgumentException")
    void invalidDateRange_ThrowsIllegalArgument() {
        LocalDate start = LocalDate.of(2024, 3, 1);
        LocalDate end   = LocalDate.of(2024, 1, 1);
        assertThatThrownBy(() -> service.getSpendingSummary(principal, start, end))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("startDate");
    }

    @Test
    @DisplayName("Same startDate and endDate is accepted as valid (single day range)")
    void sameDateRange_IsValid() {
        LocalDate date = LocalDate.of(2024, 6, 15);
        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of(account));
        when(transactionRepository.findByAccountIdsAndDateRange(
                any(), any(), any(), any(Pageable.class)))
                .thenReturn(Page.empty());
        // Should not throw
        SpendingSummaryResponse response = service.getSpendingSummary(principal, date, date);
        assertThat(response).isNotNull();
    }

    // =========================================================================
    // Accounting semantics — incoming / outgoing
    // =========================================================================

    @Test
    @DisplayName("Outgoing TRANSFER is counted in totalOutgoing, not totalIncoming")
    void outgoingTransfer_CountedInOutgoing() {
        Customer other_c = new Customer("Other User", "other@bank.com", "hash", "1234567891", Customer.OnboardingStatus.APPROVED, Customer.Role.CUSTOMER);
        other_c.setCustomerId(2L);
        Account other = new Account(other_c, "100000000002", Account.AccountType.SAVINGS, new BigDecimal("500.00"), Account.AccountStatus.ACTIVE);
        other.setAccountId(20L);

        Transaction tx = buildTx("TXN-out", account, other,
                new BigDecimal("500.00"), Transaction.TransactionType.TRANSFER, "Payment");

        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of(account));
        when(transactionRepository.findByAccountIdsAndDateRange(any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(tx)));

        SpendingSummaryResponse summary = service.getSpendingSummary(principal, null, null);
        assertThat(summary.getTotalOutgoing()).isEqualByComparingTo("500.00");
        assertThat(summary.getTotalIncoming()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("Incoming TRANSFER is counted in totalIncoming, not totalOutgoing")
    void incomingTransfer_CountedInIncoming() {
        Customer other_c = new Customer("Other User", "other@bank.com", "hash", "1234567891", Customer.OnboardingStatus.APPROVED, Customer.Role.CUSTOMER);
        other_c.setCustomerId(2L);
        Account other = new Account(other_c, "100000000002", Account.AccountType.SAVINGS, new BigDecimal("500.00"), Account.AccountStatus.ACTIVE);
        other.setAccountId(20L);

        Transaction tx = buildTx("TXN-in", other, account,
                new BigDecimal("300.00"), Transaction.TransactionType.TRANSFER, "Incoming");

        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of(account));
        when(transactionRepository.findByAccountIdsAndDateRange(any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(tx)));

        SpendingSummaryResponse summary = service.getSpendingSummary(principal, null, null);
        assertThat(summary.getTotalIncoming()).isEqualByComparingTo("300.00");
        assertThat(summary.getTotalOutgoing()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("DEPOSIT is counted as INCOME (incoming), not outgoing spending")
    void deposit_CountedAsIncoming_NotOutgoing() {
        Transaction tx = buildTx("DEP-abc", null, account,
                new BigDecimal("1000.00"), Transaction.TransactionType.DEPOSIT, "Admin deposit");

        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of(account));
        when(transactionRepository.findByAccountIdsAndDateRange(any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(tx)));

        SpendingSummaryResponse summary = service.getSpendingSummary(principal, null, null);
        assertThat(summary.getTotalIncoming()).isEqualByComparingTo("1000.00");
        assertThat(summary.getTotalOutgoing()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("WELCOME_BONUS is counted as INCOME (incoming), not outgoing spending")
    void welcomeBonus_CountedAsIncoming_NotOutgoing() {
        Transaction tx = buildTx("WB-100000000001", null, account,
                new BigDecimal("1000.00"), Transaction.TransactionType.WELCOME_BONUS, "Welcome bonus credit");

        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of(account));
        when(transactionRepository.findByAccountIdsAndDateRange(any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(tx)));

        SpendingSummaryResponse summary = service.getSpendingSummary(principal, null, null);
        assertThat(summary.getTotalIncoming()).isEqualByComparingTo("1000.00");
        assertThat(summary.getTotalOutgoing()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("DEPOSIT category total accumulates in INCOME bucket, not in spending categories")
    void deposit_CategoryTotal_GoesToIncomeBucket() {
        Transaction tx = buildTx("DEP-xyz", null, account,
                new BigDecimal("500.00"), Transaction.TransactionType.DEPOSIT, "Admin deposit");

        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of(account));
        when(transactionRepository.findByAccountIdsAndDateRange(any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(tx)));

        SpendingSummaryResponse summary = service.getSpendingSummary(principal, null, null);
        assertThat(summary.getCategoryTotals()).containsKey(TransactionCategory.INCOME);
        assertThat(summary.getCategoryTotals().get(TransactionCategory.INCOME)).isEqualByComparingTo("500.00");
        // No spending category should contain deposit amount
        assertThat(summary.getCategoryTotals()).doesNotContainKey(TransactionCategory.FOOD);
    }

    // =========================================================================
    // Categorized transaction filtering
    // =========================================================================

    @Test
    @DisplayName("Category filter returns only transactions matching that category")
    void categoryFilter_ReturnsOnlyMatchingCategory() {
        Customer other_c = new Customer("Other User", "other@bank.com", "hash", "1234567891", Customer.OnboardingStatus.APPROVED, Customer.Role.CUSTOMER);
        other_c.setCustomerId(2L);
        Account other = new Account(other_c, "100000000002", Account.AccountType.SAVINGS, new BigDecimal("500.00"), Account.AccountStatus.ACTIVE);
        other.setAccountId(20L);

        Transaction food = buildTx("TXN-food", account, other,
                new BigDecimal("200.00"), Transaction.TransactionType.TRANSFER, "food delivery");
        Transaction shopping = buildTx("TXN-shop", account, other,
                new BigDecimal("400.00"), Transaction.TransactionType.TRANSFER, "Amazon purchase");

        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of(account));
        when(transactionRepository.findByAccountIdsAndDateRange(
                eq(List.of(10L)), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(food, shopping)));

        Page<CategorizedTransactionResponse> result =
                service.getCategorizedTransactions(principal, null, null, TransactionCategory.FOOD, 0, 20);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getCategory()).isEqualTo(TransactionCategory.FOOD);
    }

    @Test
    @DisplayName("Empty date range with valid dates returns summary with zero transactions")
    void emptyTransactionList_WithDateRange_ReturnsZeros() {
        LocalDate start = LocalDate.of(2020, 1, 1);
        LocalDate end   = LocalDate.of(2020, 1, 31);

        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of(account));
        when(transactionRepository.findByAccountIdsAndDateRange(any(), any(), any(), any(Pageable.class)))
                .thenReturn(Page.empty());

        SpendingSummaryResponse summary = service.getSpendingSummary(principal, start, end);
        assertThat(summary.getTotalIncoming()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(summary.getTransactionCount()).isZero();
        assertThat(summary.getStartDate()).isEqualTo("2020-01-01");
        assertThat(summary.getEndDate()).isEqualTo("2020-01-31");
    }

    // =========================================================================
    // Activity alerts
    // =========================================================================

    @Test
    @DisplayName("Large outgoing transfer triggers LARGE_TRANSACTION alert")
    void largeOutgoingTransfer_TriggersAlert() {
        Customer other_c = new Customer("Other User", "other@bank.com", "hash", "1234567891", Customer.OnboardingStatus.APPROVED, Customer.Role.CUSTOMER);
        Account other = new Account(other_c, "100000000002", Account.AccountType.SAVINGS, new BigDecimal("500.00"), Account.AccountStatus.ACTIVE);
        Transaction largeTx = buildTx("TXN-large", account, other,
                new BigDecimal("75000.00"), Transaction.TransactionType.TRANSFER, "Large transfer");
        largeTx.setCreatedAt(Instant.now());

        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of(account));
        when(transactionRepository.findOutgoingTransfersByAccountIds(List.of(10L)))
                .thenReturn(List.of(largeTx));

        List<ActivityAlertResponse> alerts = service.getActivityAlerts(principal);
        assertThat(alerts).anyMatch(a -> "LARGE_TRANSACTION".equals(a.getRule()));
    }

    @Test
    @DisplayName("Many rapid outgoing transfers trigger RAPID_OUTGOING alert")
    void manyRapidTransfers_TriggersRapidOutgoingAlert() {
        Customer other_c = new Customer("Other User", "other@bank.com", "hash", "1234567891", Customer.OnboardingStatus.APPROVED, Customer.Role.CUSTOMER);
        Account other = new Account(other_c, "100000000002", Account.AccountType.SAVINGS, new BigDecimal("500.00"), Account.AccountStatus.ACTIVE);
        Instant now = Instant.now();
        List<Transaction> rapidTxs = new java.util.ArrayList<>();
        for (int i = 0; i < 6; i++) {
            Transaction tx = buildTx("TXN-rapid-" + i, account, other,
                    new BigDecimal("100.00"), Transaction.TransactionType.TRANSFER, "quick transfer");
            tx.setCreatedAt(now.minusSeconds(i * 60));
            rapidTxs.add(tx);
        }

        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of(account));
        when(transactionRepository.findOutgoingTransfersByAccountIds(List.of(10L)))
                .thenReturn(rapidTxs);

        List<ActivityAlertResponse> alerts = service.getActivityAlerts(principal);
        assertThat(alerts).anyMatch(a -> "RAPID_OUTGOING".equals(a.getRule()));
    }

    @Test
    @DisplayName("Small incoming deposits do not generate any alerts")
    void incomingDeposits_DoNotGenerateAlerts() {
        // Note: the detector receives only outgoing transfers from the repo query —
        // simulating an empty list here as the repo returns no outgoing transfers
        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of(account));
        when(transactionRepository.findOutgoingTransfersByAccountIds(List.of(10L)))
                .thenReturn(List.of()); // no outgoing transfers

        assertThat(service.getActivityAlerts(principal)).isEmpty();
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private Transaction buildTx(String ref,
                                 Account source,
                                 Account dest,
                                 BigDecimal amount,
                                 Transaction.TransactionType type,
                                 String desc) {
        Transaction tx = new Transaction(ref, source, dest, amount,
                Transaction.TransactionStatus.SUCCESS, desc, type);
        tx.setCreatedAt(Instant.now());
        return tx;
    }
}
