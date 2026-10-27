package com.bankingsystem.banksystem.exception;

/**
 * Thrown when a customer tries to log in while in PENDING or REJECTED status.
 */
public class CustomerNotEligibleForLoginException extends RuntimeException {

    public CustomerNotEligibleForLoginException(String message) {
        super(message);
    }
}
