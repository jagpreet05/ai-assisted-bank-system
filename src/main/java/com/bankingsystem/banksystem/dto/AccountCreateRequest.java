package com.bankingsystem.banksystem.dto;

import com.bankingsystem.banksystem.entity.Account;

/**
 * Request payload for creating a new bank account.
 *
 * <p>Notice that customer identity is derived securely from the authenticated JWT token.
 * Account numbers are server-generated, and opening balance is always 0.00.
 */
public class AccountCreateRequest {

    /** Optional customer ID. If omitted, derived from the authenticated JWT principal. */
    private Long customerId;

    private Account.AccountType accountType;

    public AccountCreateRequest() {
    }

    public AccountCreateRequest(Long customerId, Account.AccountType accountType) {
        this.customerId = customerId;
        this.accountType = accountType;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        this.customerId = customerId;
    }

    public Account.AccountType getAccountType() {
        return accountType;
    }

    public void setAccountType(Account.AccountType accountType) {
        this.accountType = accountType;
    }
}
