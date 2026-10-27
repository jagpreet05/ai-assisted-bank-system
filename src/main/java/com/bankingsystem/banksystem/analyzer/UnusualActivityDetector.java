package com.bankingsystem.banksystem.analyzer;

import com.bankingsystem.banksystem.entity.Transaction;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Rule-based unusual-activity detector.
 *
 * <h2>Detection Rules</h2>
 * <p>Rules are transparent, configurable, and non-blocking. Results are review alerts
 * only — no transaction is blocked, no balance is changed, and no label of confirmed
 * fraud is applied.
 *
 * <ul>
 *   <li><b>LARGE_TRANSACTION</b>: an outgoing TRANSFER amount exceeds
 *       {@code analyzer.alert.large-transaction-threshold} (default ₹50,000).</li>
 *   <li><b>RAPID_OUTGOING</b>: more than {@code analyzer.alert.rapid-tx-count} outgoing
 *       TRANSFERs (default 5) within {@code analyzer.alert.rapid-tx-window-minutes}
 *       (default 60 minutes) of the most recent transaction.</li>
 * </ul>
 *
 * <p>Incoming DEPOSIT and WELCOME_BONUS transactions are never flagged — only outgoing
 * TRANSFER-type transactions trigger these rules.
 */
@Component
public class UnusualActivityDetector {

    /** Configurable large-transaction threshold (default ₹50,000). */
    private final BigDecimal largeTransactionThreshold;

    /** Configurable rapid-outgoing count threshold (default 5). */
    private final int rapidTxCount;

    /** Configurable rapid-outgoing time window in minutes (default 60). */
    private final long rapidTxWindowMinutes;

    public UnusualActivityDetector(
            @Value("${analyzer.alert.large-transaction-threshold:50000}") BigDecimal largeTransactionThreshold,
            @Value("${analyzer.alert.rapid-tx-count:5}") int rapidTxCount,
            @Value("${analyzer.alert.rapid-tx-window-minutes:60}") long rapidTxWindowMinutes) {
        this.largeTransactionThreshold = largeTransactionThreshold;
        this.rapidTxCount = rapidTxCount;
        this.rapidTxWindowMinutes = rapidTxWindowMinutes;
    }

    /**
     * Analyses a list of a customer's outgoing transactions and returns review alerts.
     *
     * @param outgoingTransfers list of outgoing TRANSFER transactions, ordered by createdAt descending
     * @return list of {@link ActivityAlert} — may be empty if no rule triggers
     */
    public List<ActivityAlert> detectAlerts(List<Transaction> outgoingTransfers) {
        List<ActivityAlert> alerts = new ArrayList<>();

        if (outgoingTransfers == null || outgoingTransfers.isEmpty()) {
            return alerts;
        }

        for (Transaction tx : outgoingTransfers) {
            // Rule 1: Large transaction
            if (tx.getAmount() != null
                    && tx.getAmount().compareTo(largeTransactionThreshold) > 0) {
                alerts.add(new ActivityAlert(
                        "LARGE_TRANSACTION",
                        String.format("Outgoing transfer of ₹%s exceeds the large-transaction threshold of ₹%s.",
                                tx.getAmount().toPlainString(), largeTransactionThreshold.toPlainString()),
                        tx.getTransactionReference(),
                        tx.getAmount(),
                        tx.getCreatedAt()
                ));
            }
        }

        // Rule 2: Rapid outgoing transactions within a sliding window
        // Use the most recent transaction's timestamp as the anchor point.
        Instant anchor = outgoingTransfers.get(0).getCreatedAt();
        if (anchor != null) {
            Instant windowStart = anchor.minusSeconds(rapidTxWindowMinutes * 60L);
            long countInWindow = outgoingTransfers.stream()
                    .filter(tx -> tx.getCreatedAt() != null && !tx.getCreatedAt().isBefore(windowStart))
                    .count();

            if (countInWindow > rapidTxCount) {
                alerts.add(new ActivityAlert(
                        "RAPID_OUTGOING",
                        String.format("%d outgoing transfers detected within a %d-minute window (threshold: %d).",
                                countInWindow, rapidTxWindowMinutes, rapidTxCount),
                        null,
                        null,
                        anchor
                ));
            }
        }

        return alerts;
    }

    // -------------------------------------------------------------------------
    // Getters for test access
    // -------------------------------------------------------------------------

    public BigDecimal getLargeTransactionThreshold() {
        return largeTransactionThreshold;
    }

    public int getRapidTxCount() {
        return rapidTxCount;
    }

    public long getRapidTxWindowMinutes() {
        return rapidTxWindowMinutes;
    }
}
