package com.bankingsystem.banksystem.exception;

/**
 * Exception thrown when an account is not in an eligible operational state (e.g. FROZEN or CLOSED).
 */
public class AccountNotEligibleException extends RuntimeException {
    public AccountNotEligibleException(String message) {
        super(message);
    }
}
