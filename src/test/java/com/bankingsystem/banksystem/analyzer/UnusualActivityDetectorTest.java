package com.bankingsystem.banksystem.analyzer;

import com.bankingsystem.banksystem.entity.Account;
import com.bankingsystem.banksystem.entity.Customer;
import com.bankingsystem.banksystem.entity.Transaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link UnusualActivityDetector}.
 *
 * Covers large-transaction alerts, rapid-outgoing alerts, empty input,
 * and the boundary between incoming/outgoing transaction handling.
 */
class UnusualActivityDetectorTest {

    /** Thresholds matching application defaults. */
    private static final BigDecimal THRESHOLD = new BigDecimal("50000");
    private static final int RAPID_COUNT = 5;
    private static final long RAPID_WINDOW_MINUTES = 60L;

    private UnusualActivityDetector detector;

    @BeforeEach
    void setUp() {
        detector = new UnusualActivityDetector(THRESHOLD, RAPID_COUNT, RAPID_WINDOW_MINUTES);
    }

    // -------------------------------------------------------------------------
    // Constructor / configuration
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("Default thresholds are set correctly")
    void defaultThresholds_AreSetCorrectly() {
        assertThat(detector.getLargeTransactionThreshold()).isEqualByComparingTo(THRESHOLD);
        assertThat(detector.getRapidTxCount()).isEqualTo(RAPID_COUNT);
        assertThat(detector.getRapidTxWindowMinutes()).isEqualTo(RAPID_WINDOW_MINUTES);
    }

    // -------------------------------------------------------------------------
    // Empty / null input
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("Empty transaction list returns no alerts")
    void emptyList_ReturnsNoAlerts() {
        assertThat(detector.detectAlerts(List.of())).isEmpty();
    }

    @Test
    @DisplayName("Null input returns no alerts")
    void nullInput_ReturnsNoAlerts() {
        assertThat(detector.detectAlerts(null)).isEmpty();
    }

    // -------------------------------------------------------------------------
    // LARGE_TRANSACTION rule
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("Amount exactly at threshold does NOT trigger LARGE_TRANSACTION")
    void amountAtThreshold_DoesNotTrigger() {
        Transaction tx = buildTx("TXN-exact", THRESHOLD, Instant.now());
        List<ActivityAlert> alerts = detector.detectAlerts(List.of(tx));
        assertThat(alerts).noneMatch(a -> "LARGE_TRANSACTION".equals(a.getRule()));
    }

    @Test
    @DisplayName("Amount one paisa above threshold triggers LARGE_TRANSACTION")
    void amountAboveThreshold_TriggersLargeTransaction() {
        BigDecimal overThreshold = THRESHOLD.add(new BigDecimal("0.01"));
        Transaction tx = buildTx("TXN-big", overThreshold, Instant.now());
        List<ActivityAlert> alerts = detector.detectAlerts(List.of(tx));
        assertThat(alerts).anyMatch(a -> "LARGE_TRANSACTION".equals(a.getRule()));
    }

    @Test
    @DisplayName("LARGE_TRANSACTION alert contains correct reference and amount")
    void largeTransaction_ContainsCorrectDetails() {
        BigDecimal amount = new BigDecimal("75000.00");
        Transaction tx = buildTx("TXN-large-ref", amount, Instant.now());
        List<ActivityAlert> alerts = detector.detectAlerts(List.of(tx));

        ActivityAlert alert = alerts.stream()
                .filter(a -> "LARGE_TRANSACTION".equals(a.getRule()))
                .findFirst()
                .orElseThrow();

        assertThat(alert.getTransactionReference()).isEqualTo("TXN-large-ref");
        assertThat(alert.getAmount()).isEqualByComparingTo(amount);
    }

    @Test
    @DisplayName("Multiple large transactions each generate their own LARGE_TRANSACTION alert")
    void multipleLargeTransactions_EachGenerateAlert() {
        List<Transaction> txs = List.of(
                buildTx("TXN-1", new BigDecimal("60000"), Instant.now()),
                buildTx("TXN-2", new BigDecimal("80000"), Instant.now()),
                buildTx("TXN-3", new BigDecimal("10000"), Instant.now())  // below threshold
        );
        long largeAlerts = detector.detectAlerts(txs).stream()
                .filter(a -> "LARGE_TRANSACTION".equals(a.getRule()))
                .count();
        assertThat(largeAlerts).isEqualTo(2);
    }

    // -------------------------------------------------------------------------
    // RAPID_OUTGOING rule
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("Exactly at rapid-outgoing threshold count does NOT trigger RAPID_OUTGOING")
    void exactlyAtRapidCount_DoesNotTrigger() {
        // Threshold is 5 — 5 transactions within window → no alert
        List<Transaction> txs = buildRecentTxList(RAPID_COUNT, new BigDecimal("100.00"));
        assertThat(detector.detectAlerts(txs)).noneMatch(a -> "RAPID_OUTGOING".equals(a.getRule()));
    }

    @Test
    @DisplayName("One above rapid-outgoing count triggers RAPID_OUTGOING")
    void oneAboveRapidCount_TriggersRapidOutgoing() {
        List<Transaction> txs = buildRecentTxList(RAPID_COUNT + 1, new BigDecimal("100.00"));
        assertThat(detector.detectAlerts(txs)).anyMatch(a -> "RAPID_OUTGOING".equals(a.getRule()));
    }

    @Test
    @DisplayName("Transactions outside the time window are not counted for RAPID_OUTGOING")
    void oldTransactions_AreNotCountedInWindow() {
        // Most recent transaction at T=now, old transaction at T - 2 hours (outside 60-min window)
        Instant now = Instant.now();
        List<Transaction> txs = new ArrayList<>();
        // 5 recent (within 60-min window)
        for (int i = 0; i < RAPID_COUNT; i++) {
            txs.add(buildTx("TXN-recent-" + i, new BigDecimal("100"), now.minusSeconds(i * 60)));
        }
        // 2 old (more than 60 minutes before the most recent)
        txs.add(buildTx("TXN-old-1", new BigDecimal("100"), now.minusSeconds(3600 + 60)));
        txs.add(buildTx("TXN-old-2", new BigDecimal("100"), now.minusSeconds(7200)));

        // 5 in window == threshold → no alert
        assertThat(detector.detectAlerts(txs)).noneMatch(a -> "RAPID_OUTGOING".equals(a.getRule()));
    }

    // -------------------------------------------------------------------------
    // No false positives for incoming / small transactions
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("Small outgoing transactions do not trigger LARGE_TRANSACTION")
    void smallTransactions_DoNotTriggerLarge() {
        List<Transaction> txs = List.of(
                buildTx("TXN-small-1", new BigDecimal("500.00"), Instant.now()),
                buildTx("TXN-small-2", new BigDecimal("1000.00"), Instant.now())
        );
        assertThat(detector.detectAlerts(txs)).noneMatch(a -> "LARGE_TRANSACTION".equals(a.getRule()));
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private List<Transaction> buildRecentTxList(int count, BigDecimal amount) {
        Instant anchor = Instant.now();
        List<Transaction> txs = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            txs.add(buildTx("TXN-rapid-" + i, amount, anchor.minusSeconds(i * 30)));
        }
        return txs;
    }

    private Transaction buildTx(String reference, BigDecimal amount, Instant createdAt) {
        Customer customer = new Customer("Test User", "test@bank.com", "hash", null, Customer.OnboardingStatus.APPROVED, Customer.Role.CUSTOMER);

        Account source = new Account(customer, "100000000001", Account.AccountType.SAVINGS, new BigDecimal("10000.00"), Account.AccountStatus.ACTIVE);
        Account dest = new Account(customer, "100000000002", Account.AccountType.SAVINGS, new BigDecimal("10000.00"), Account.AccountStatus.ACTIVE);

        Transaction tx = new Transaction(
                reference,
                source,
                dest,
                amount,
                Transaction.TransactionStatus.SUCCESS,
                "Test transfer",
                Transaction.TransactionType.TRANSFER
        );
        tx.setCreatedAt(createdAt);
        return tx;
    }
}
