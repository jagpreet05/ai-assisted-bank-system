package com.bankingsystem.banksystem.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Request payload for fund transfers.
 *
 * <p>Callers must specify the recipient account number and positive amount.
 * The source account may be specified explicitly (required if the customer has multiple active accounts),
 * or omitted (defaulting to the customer's sole active account).
 * The sender customer identity is derived from the JWT, never from this payload.
 */
public class TransferRequest {

    @Size(max = 20, message = "Source account number cannot exceed 20 characters")
    private String sourceAccountNumber;

    @NotBlank(message = "Recipient account number is required")
    @Size(max = 20, message = "Recipient account number cannot exceed 20 characters")
    private String recipientAccountNumber;

    @NotNull(message = "Transfer amount is required")
    @DecimalMin(value = "0.01", message = "Transfer amount must be strictly greater than zero (minimum 0.01)")
    @Digits(integer = 17, fraction = 2, message = "Transfer amount must have at most 17 integer digits and 2 decimal places")
    private BigDecimal amount;

    @Size(max = 255, message = "Description cannot exceed 255 characters")
    private String description;

    public TransferRequest() {
    }

    public TransferRequest(String recipientAccountNumber, BigDecimal amount, String description) {
        this(null, recipientAccountNumber, amount, description);
    }

    public TransferRequest(String sourceAccountNumber, String recipientAccountNumber, BigDecimal amount, String description) {
        this.sourceAccountNumber = sourceAccountNumber;
        this.recipientAccountNumber = recipientAccountNumber;
        this.amount = amount;
        this.description = description;
    }

    public String getSourceAccountNumber() {
        return sourceAccountNumber;
    }

    public void setSourceAccountNumber(String sourceAccountNumber) {
        this.sourceAccountNumber = sourceAccountNumber;
    }

    public String getRecipientAccountNumber() {
        return recipientAccountNumber;
    }

    public void setRecipientAccountNumber(String recipientAccountNumber) {
        this.recipientAccountNumber = recipientAccountNumber;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
