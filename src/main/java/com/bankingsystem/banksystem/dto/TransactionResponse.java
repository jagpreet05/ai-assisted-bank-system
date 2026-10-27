package com.bankingsystem.banksystem.dto;

import com.bankingsystem.banksystem.entity.Transaction;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Response payload representing a transaction in history.
 *
 * <p>Includes direction ({@link Direction#INCOMING} or {@link Direction#OUTGOING}),
 * transaction type, and the counterparty account number relative to the authenticated customer's account.
 */
public class TransactionResponse {

    public enum Direction {
        INCOMING,
        OUTGOING
    }

    private Long transactionId;
    private String transactionReference;
    private String sourceAccountNumber;
    private String destinationAccountNumber;
    private String counterpartyAccountNumber;
    private Direction direction;
    private String transactionType;
    private BigDecimal amount;
    private String status;
    private String description;
    private Instant createdAt;

    public TransactionResponse() {
    }

    public TransactionResponse(Long transactionId,
                               String transactionReference,
                               String sourceAccountNumber,
                               String destinationAccountNumber,
                               String counterpartyAccountNumber,
                               Direction direction,
                               String transactionType,
                               BigDecimal amount,
                               String status,
                               String description,
                               Instant createdAt) {
        this.transactionId = transactionId;
        this.transactionReference = transactionReference;
        this.sourceAccountNumber = sourceAccountNumber;
        this.destinationAccountNumber = destinationAccountNumber;
        this.counterpartyAccountNumber = counterpartyAccountNumber;
        this.direction = direction;
        this.transactionType = transactionType;
        this.amount = amount;
        this.status = status;
        this.description = description;
        this.createdAt = createdAt;
    }

    public TransactionResponse(Long transactionId,
                               String transactionReference,
                               String sourceAccountNumber,
                               String destinationAccountNumber,
                               String counterpartyAccountNumber,
                               Direction direction,
                               BigDecimal amount,
                               String status,
                               String description,
                               Instant createdAt) {
        this(transactionId, transactionReference, sourceAccountNumber, destinationAccountNumber, counterpartyAccountNumber, direction, "TRANSFER", amount, status, description, createdAt);
    }

    /**
     * Converts a Transaction entity into a TransactionResponse relative to a customer ID.
     */
    public static TransactionResponse fromEntityForCustomer(Transaction transaction, Long customerId) {
        Long sourceCustomerId = (transaction.getSourceAccount() != null && transaction.getSourceAccount().getCustomer() != null)
                ? transaction.getSourceAccount().getCustomer().getCustomerId()
                : null;
        Long destCustomerId = (transaction.getDestinationAccount() != null && transaction.getDestinationAccount().getCustomer() != null)
                ? transaction.getDestinationAccount().getCustomer().getCustomerId()
                : null;

        String sourceAccNum = transaction.getSourceAccount() != null
                ? transaction.getSourceAccount().getAccountNumber()
                : null;
        String destAccNum = transaction.getDestinationAccount() != null
                ? transaction.getDestinationAccount().getAccountNumber()
                : null;

        Direction direction;
        String counterparty;
        if (customerId != null && customerId.equals(sourceCustomerId)) {
            direction = Direction.OUTGOING;
            counterparty = destAccNum;
        } else if (customerId != null && customerId.equals(destCustomerId)) {
            direction = Direction.INCOMING;
            counterparty = sourceAccNum != null ? sourceAccNum : (transaction.getTransactionType() != null ? transaction.getTransactionType().name() : "SYSTEM");
        } else {
            direction = null;
            counterparty = null;
        }

        String typeName = transaction.getTransactionType() != null ? transaction.getTransactionType().name() : "TRANSFER";

        return new TransactionResponse(
                transaction.getTransactionId(),
                transaction.getTransactionReference(),
                sourceAccNum,
                destAccNum,
                counterparty,
                direction,
                typeName,
                transaction.getAmount(),
                transaction.getStatus() != null ? transaction.getStatus().name() : null,
                transaction.getDescription(),
                transaction.getCreatedAt()
        );
    }

    public Long getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(Long transactionId) {
        this.transactionId = transactionId;
    }

    public String getTransactionReference() {
        return transactionReference;
    }

    public void setTransactionReference(String transactionReference) {
        this.transactionReference = transactionReference;
    }

    public String getSourceAccountNumber() {
        return sourceAccountNumber;
    }

    public void setSourceAccountNumber(String sourceAccountNumber) {
        this.sourceAccountNumber = sourceAccountNumber;
    }

    public String getDestinationAccountNumber() {
        return destinationAccountNumber;
    }

    public void setDestinationAccountNumber(String destinationAccountNumber) {
        this.destinationAccountNumber = destinationAccountNumber;
    }

    public String getCounterpartyAccountNumber() {
        return counterpartyAccountNumber;
    }

    public void setCounterpartyAccountNumber(String counterpartyAccountNumber) {
        this.counterpartyAccountNumber = counterpartyAccountNumber;
    }

    public Direction getDirection() {
        return direction;
    }

    public void setDirection(Direction direction) {
        this.direction = direction;
    }

    public String getTransactionType() {
        return transactionType;
    }

    public void setTransactionType(String transactionType) {
        this.transactionType = transactionType;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
