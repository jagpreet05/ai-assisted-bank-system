package com.bankingsystem.banksystem.analyzer;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * An immutable review alert produced by {@link UnusualActivityDetector}.
 *
 * <p>Alerts are informational only. They do not block transactions, change balances,
 * or carry a confirmed-fraud label. The {@code rule} field identifies which detection
 * rule triggered the alert; {@code transactionReference} may be null for aggregate rules
 * such as {@code RAPID_OUTGOING}.
 */
public class ActivityAlert {

    private final String rule;
    private final String reason;
    private final String transactionReference;
    private final BigDecimal amount;
    private final Instant detectedAt;

    public ActivityAlert(String rule,
                         String reason,
                         String transactionReference,
                         BigDecimal amount,
                         Instant detectedAt) {
        this.rule = rule;
        this.reason = reason;
        this.transactionReference = transactionReference;
        this.amount = amount;
        this.detectedAt = detectedAt;
    }

    public String getRule() {
        return rule;
    }

    public String getReason() {
        return reason;
    }

    public String getTransactionReference() {
        return transactionReference;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public Instant getDetectedAt() {
        return detectedAt;
    }
}
