package com.bankingsystem.banksystem.exception;

/**
 * Exception thrown when transfer parameters or rules are violated (e.g. self-transfer, invalid amount scale).
 */
public class InvalidTransferException extends RuntimeException {
    public InvalidTransferException(String message) {
        super(message);
    }
}
