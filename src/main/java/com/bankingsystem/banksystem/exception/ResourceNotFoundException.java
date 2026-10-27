package com.bankingsystem.banksystem.exception;

/**
 * Thrown when an expected entity (Customer, Account) cannot be found by identifier.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
