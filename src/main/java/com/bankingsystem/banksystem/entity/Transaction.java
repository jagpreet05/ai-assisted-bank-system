package com.bankingsystem.banksystem.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

/**
 * Transaction — JPA entity mapped to the {@code transactions} table.
 *
 * <p>Represents an immutable ledger record of a fund movement (transfer, deposit, or welcome bonus).
 * Uses {@link BigDecimal} for exact decimal monetary amounts (precision 19, scale 2).
 */
@Entity
@Table(name = "transactions")
public class Transaction {

    public enum TransactionStatus {
        SUCCESS,
        FAILED
    }

    public enum TransactionType {
        TRANSFER,
        WELCOME_BONUS,
        DEPOSIT
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "transaction_id")
    private Long transactionId;

    @Column(name = "transaction_reference", nullable = false, unique = true, length = 64)
    private String transactionReference;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "source_account_id", nullable = true)
    private Account sourceAccount;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "destination_account_id", nullable = false)
    private Account destinationAccount;

    @Column(name = "amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private TransactionStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false, length = 20)
    private TransactionType transactionType = TransactionType.TRANSFER;

    @Column(name = "description", length = 255)
    private String description;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    // -----------------------------------------------------------------
    // Lifecycle Callbacks
    // -----------------------------------------------------------------

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
        if (this.status == null) {
            this.status = TransactionStatus.SUCCESS;
        }
        if (this.transactionType == null) {
            this.transactionType = TransactionType.TRANSFER;
        }
    }

    // -----------------------------------------------------------------
    // Constructors
    // -----------------------------------------------------------------

    protected Transaction() {
        // Required by JPA
    }

    public Transaction(String transactionReference,
                       Account sourceAccount,
                       Account destinationAccount,
                       BigDecimal amount,
                       TransactionStatus status,
                       String description) {
        this(transactionReference, sourceAccount, destinationAccount, amount, status, description, TransactionType.TRANSFER);
    }

    public Transaction(String transactionReference,
                       Account sourceAccount,
                       Account destinationAccount,
                       BigDecimal amount,
                       TransactionStatus status,
                       String description,
                       TransactionType transactionType) {
        this.transactionReference = transactionReference;
        this.sourceAccount = sourceAccount;
        this.destinationAccount = destinationAccount;
        this.amount = amount != null ? amount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.status = status != null ? status : TransactionStatus.SUCCESS;
        this.description = description;
        this.transactionType = transactionType != null ? transactionType : TransactionType.TRANSFER;
    }

    // -----------------------------------------------------------------
    // Getters and Setters
    // -----------------------------------------------------------------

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

    public Account getSourceAccount() {
        return sourceAccount;
    }

    public void setSourceAccount(Account sourceAccount) {
        this.sourceAccount = sourceAccount;
    }

    public Account getDestinationAccount() {
        return destinationAccount;
    }

    public void setDestinationAccount(Account destinationAccount) {
        this.destinationAccount = destinationAccount;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount != null ? amount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public TransactionStatus getStatus() {
        return status;
    }

    public void setStatus(TransactionStatus status) {
        this.status = status;
    }

    public TransactionType getTransactionType() {
        return transactionType;
    }

    public void setTransactionType(TransactionType transactionType) {
        this.transactionType = transactionType != null ? transactionType : TransactionType.TRANSFER;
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

    @Override
    public String toString() {
        return "Transaction{" +
                "transactionId=" + transactionId +
                ", transactionReference='" + transactionReference + '\'' +
                ", amount=" + amount +
                ", status=" + status +
                ", transactionType=" + transactionType +
                ", description='" + description + '\'' +
                ", createdAt=" + createdAt +
                '}';
    }
}
