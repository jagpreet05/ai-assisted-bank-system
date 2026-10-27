package com.bankingsystem.banksystem.exception;

/**
 * Thrown when an attempt is made to register with an email address that is already in use.
 */
public class DuplicateEmailException extends RuntimeException {

    public DuplicateEmailException(String message) {
        super(message);
    }
}
