package com.bankingsystem.banksystem.dto;

import com.bankingsystem.banksystem.analyzer.TransactionCategory;
import com.bankingsystem.banksystem.entity.Transaction;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Response payload for a single categorized transaction.
 *
 * <p>Extends the standard transaction view with an inferred {@link TransactionCategory}.
 * The category is analytical only — it does not modify the underlying ledger record.
 */
public class CategorizedTransactionResponse {

    private Long transactionId;
    private String transactionReference;
    private String transactionType;
    private TransactionCategory category;
    private BigDecimal amount;
    private String direction;
    private String sourceAccountNumber;
    private String destinationAccountNumber;
    private String description;
    private String status;
    private Instant createdAt;

    public CategorizedTransactionResponse() {
    }

    public CategorizedTransactionResponse(Long transactionId,
                                          String transactionReference,
                                          String transactionType,
                                          TransactionCategory category,
                                          BigDecimal amount,
                                          String direction,
                                          String sourceAccountNumber,
                                          String destinationAccountNumber,
                                          String description,
                                          String status,
                                          Instant createdAt) {
        this.transactionId = transactionId;
        this.transactionReference = transactionReference;
        this.transactionType = transactionType;
        this.category = category;
        this.amount = amount;
        this.direction = direction;
        this.sourceAccountNumber = sourceAccountNumber;
        this.destinationAccountNumber = destinationAccountNumber;
        this.description = description;
        this.status = status;
        this.createdAt = createdAt;
    }

    /**
     * Builds a CategorizedTransactionResponse from a ledger entity relative to a customer.
     *
     * @param tx         the transaction entity
     * @param customerId the viewing customer's ID (used for direction)
     * @param category   the inferred category
     * @return populated response
     */
    public static CategorizedTransactionResponse fromEntity(Transaction tx,
                                                            Long customerId,
                                                            TransactionCategory category) {
        Long sourceCustomerId = (tx.getSourceAccount() != null && tx.getSourceAccount().getCustomer() != null)
                ? tx.getSourceAccount().getCustomer().getCustomerId() : null;

        String sourceAccNum = tx.getSourceAccount() != null ? tx.getSourceAccount().getAccountNumber() : null;
        String destAccNum = tx.getDestinationAccount() != null ? tx.getDestinationAccount().getAccountNumber() : null;

        String direction;
        if (customerId != null && customerId.equals(sourceCustomerId)) {
            direction = "OUTGOING";
        } else {
            direction = "INCOMING";
        }

        return new CategorizedTransactionResponse(
                tx.getTransactionId(),
                tx.getTransactionReference(),
                tx.getTransactionType() != null ? tx.getTransactionType().name() : "TRANSFER",
                category,
                tx.getAmount(),
                direction,
                sourceAccNum,
                destAccNum,
                tx.getDescription(),
                tx.getStatus() != null ? tx.getStatus().name() : null,
                tx.getCreatedAt()
        );
    }

    // -------------------------------------------------------------------------
    // Getters and Setters
    // -------------------------------------------------------------------------

    public Long getTransactionId() { return transactionId; }
    public void setTransactionId(Long transactionId) { this.transactionId = transactionId; }

    public String getTransactionReference() { return transactionReference; }
    public void setTransactionReference(String transactionReference) { this.transactionReference = transactionReference; }

    public String getTransactionType() { return transactionType; }
    public void setTransactionType(String transactionType) { this.transactionType = transactionType; }

    public TransactionCategory getCategory() { return category; }
    public void setCategory(TransactionCategory category) { this.category = category; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }

    public String getSourceAccountNumber() { return sourceAccountNumber; }
    public void setSourceAccountNumber(String sourceAccountNumber) { this.sourceAccountNumber = sourceAccountNumber; }

    public String getDestinationAccountNumber() { return destinationAccountNumber; }
    public void setDestinationAccountNumber(String destinationAccountNumber) { this.destinationAccountNumber = destinationAccountNumber; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
