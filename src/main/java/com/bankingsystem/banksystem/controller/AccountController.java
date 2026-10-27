package com.bankingsystem.banksystem.controller;

import com.bankingsystem.banksystem.dto.AccountCreateRequest;
import com.bankingsystem.banksystem.dto.AccountResponse;
import com.bankingsystem.banksystem.security.UserPrincipal;
import com.bankingsystem.banksystem.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Controller exposing account creation and retrieval endpoints with strict ownership enforcement.
 */
@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    /**
     * Creates a new bank account for an approved customer.
     *
     * <p>Account numbers are server-generated and opening balances are strictly zero.
     * The account owner is derived from the verified JWT principal.
     *
     * @param request creation payload containing optional account type
     * @param principal authenticated user principal
     * @return 201 Created with AccountResponse
     */
    @PostMapping
    public ResponseEntity<AccountResponse> createAccount(
            @Valid @RequestBody(required = false) AccountCreateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to create account.");
        }
        AccountCreateRequest effectiveRequest = request != null ? request : new AccountCreateRequest();
        AccountResponse response = accountService.createAccount(effectiveRequest, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Retrieves all accounts belonging to the authenticated customer.
     *
     * @param principal authenticated user principal
     * @return 200 OK with list of AccountResponse
     */
    @GetMapping("/me")
    public ResponseEntity<List<AccountResponse>> getMyAccounts(@AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required.");
        }
        List<AccountResponse> accounts = accountService.getAccountsByCustomerId(principal.getCustomerId(), principal);
        return ResponseEntity.ok(accounts);
    }

    /**
     * Lists all bank accounts owned by a specific customer.
     *
     * <p>Regular customers may only view their own accounts. Admins can view any customer's accounts.
     *
     * @param customerId ID of the target customer
     * @param principal authenticated user principal
     * @return 200 OK with list of AccountResponse
     */
    @GetMapping("/customer/{customerId}")
    public ResponseEntity<List<AccountResponse>> getAccountsByCustomerId(
            @PathVariable Long customerId,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<AccountResponse> accounts = accountService.getAccountsByCustomerId(customerId, principal);
        return ResponseEntity.ok(accounts);
    }

    /**
     * Retrieves account details by unique account number.
     *
     * <p>Regular customers may only access their own accounts.
     *
     * @param accountNumber unique account number
     * @param principal authenticated user principal
     * @return 200 OK with AccountResponse
     */
    @GetMapping("/{accountNumber}")
    public ResponseEntity<AccountResponse> getAccountByAccountNumber(
            @PathVariable String accountNumber,
            @AuthenticationPrincipal UserPrincipal principal) {
        AccountResponse response = accountService.getAccountByAccountNumber(accountNumber, principal);
        return ResponseEntity.ok(response);
    }

    /**
     * Executes an administrative deposit into a bank account.
     * Restricted to authenticated users with ROLE_ADMIN.
     *
     * @param accountNumber target account number
     * @param request deposit payload containing positive amount and optional description
     * @param principal authenticated admin principal
     * @return 200 OK with DepositResponse
     */
    @PostMapping("/{accountNumber}/deposit")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<com.bankingsystem.banksystem.dto.DepositResponse> deposit(
            @PathVariable String accountNumber,
            @Valid @RequestBody com.bankingsystem.banksystem.dto.DepositRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        com.bankingsystem.banksystem.dto.DepositResponse response = accountService.deposit(accountNumber, request, principal);
        return ResponseEntity.ok(response);
    }
}
