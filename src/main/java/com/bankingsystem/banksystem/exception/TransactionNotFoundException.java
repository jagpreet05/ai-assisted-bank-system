package com.bankingsystem.banksystem.exception;

/**
 * Exception thrown when a requested transaction cannot be found.
 */
public class TransactionNotFoundException extends RuntimeException {
    public TransactionNotFoundException(String message) {
        super(message);
    }
}
