package com.bankingsystem.banksystem.exception;

/**
 * Thrown when a business operation is attempted on a customer who is in an ineligible state
 * (e.g., trying to create an account for a customer whose onboarding status is PENDING or REJECTED).
 */
public class InvalidCustomerStateException extends RuntimeException {

    public InvalidCustomerStateException(String message) {
        super(message);
    }
}
