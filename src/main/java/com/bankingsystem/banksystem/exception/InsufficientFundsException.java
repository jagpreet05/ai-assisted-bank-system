package com.bankingsystem.banksystem.exception;

/**
 * Exception thrown when an account does not possess sufficient funds for a debit operation.
 */
public class InsufficientFundsException extends RuntimeException {
    public InsufficientFundsException(String message) {
        super(message);
    }
}
