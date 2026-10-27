package com.bankingsystem.banksystem.dto;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Response payload for a single unusual-activity review alert.
 *
 * <p>Alerts are informational only — they do not block transactions, change account
 * balances, or imply confirmed fraud. They exist for customer review or manual
 * investigation.
 *
 * <ul>
 *   <li>{@code rule} — identifier of the triggered rule (e.g. {@code LARGE_TRANSACTION},
 *       {@code RAPID_OUTGOING}).</li>
 *   <li>{@code reason} — human-readable explanation including relevant thresholds.</li>
 *   <li>{@code transactionReference} — the specific transaction reference that triggered the
 *       alert, or {@code null} for aggregate rules such as {@code RAPID_OUTGOING}.</li>
 *   <li>{@code amount} — the transaction amount, or {@code null} for aggregate rules.</li>
 *   <li>{@code detectedAt} — the timestamp of the triggering transaction (or the most
 *       recent transaction in the analysis window).</li>
 * </ul>
 */
public class ActivityAlertResponse {

    private String rule;
    private String reason;
    private String transactionReference;
    private BigDecimal amount;
    private Instant detectedAt;

    public ActivityAlertResponse() {
    }

    public ActivityAlertResponse(String rule,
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

    // -------------------------------------------------------------------------
    // Getters and Setters
    // -------------------------------------------------------------------------

    public String getRule() { return rule; }
    public void setRule(String rule) { this.rule = rule; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public String getTransactionReference() { return transactionReference; }
    public void setTransactionReference(String transactionReference) { this.transactionReference = transactionReference; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public Instant getDetectedAt() { return detectedAt; }
    public void setDetectedAt(Instant detectedAt) { this.detectedAt = detectedAt; }
}
