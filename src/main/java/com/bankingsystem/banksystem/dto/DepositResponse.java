package com.bankingsystem.banksystem.dto;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Response payload returned upon successful execution of an ADMIN deposit.
 */
public class DepositResponse {

    private String transactionReference;
    private String accountNumber;
    private BigDecimal depositedAmount;
    private BigDecimal updatedBalance;
    private Instant timestamp;

    public DepositResponse() {
    }

    public DepositResponse(String transactionReference,
                           String accountNumber,
                           BigDecimal depositedAmount,
                           BigDecimal updatedBalance,
                           Instant timestamp) {
        this.transactionReference = transactionReference;
        this.accountNumber = accountNumber;
        this.depositedAmount = depositedAmount;
        this.updatedBalance = updatedBalance;
        this.timestamp = timestamp;
    }

    public String getTransactionReference() {
        return transactionReference;
    }

    public void setTransactionReference(String transactionReference) {
        this.transactionReference = transactionReference;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public void setAccountNumber(String accountNumber) {
        this.accountNumber = accountNumber;
    }

    public BigDecimal getDepositedAmount() {
        return depositedAmount;
    }

    public void setDepositedAmount(BigDecimal depositedAmount) {
        this.depositedAmount = depositedAmount;
    }

    public BigDecimal getUpdatedBalance() {
        return updatedBalance;
    }

    public void setUpdatedBalance(BigDecimal updatedBalance) {
        this.updatedBalance = updatedBalance;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }
}
