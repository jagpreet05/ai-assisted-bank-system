package com.bankingsystem.banksystem.exception;

/**
 * Thrown when a customer exceeds their allocated rate limit for AI assistant requests.
 */
public class RateLimitExceededException extends RuntimeException {
    public RateLimitExceededException(String message) {
        super(message);
    }
}
