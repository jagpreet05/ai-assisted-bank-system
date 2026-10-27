package com.bankingsystem.banksystem.controller;

import com.bankingsystem.banksystem.dto.TransactionResponse;
import com.bankingsystem.banksystem.security.UserPrincipal;
import com.bankingsystem.banksystem.service.TransactionService;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller exposing endpoints for customer transaction history and individual transaction details.
 */
@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    /**
     * Retrieves transaction history for the authenticated customer.
     *
     * @param principal authenticated user principal
     * @param accountNumber optional filter by specific account number
     * @param page zero-based page index (defaults to 0)
     * @param size page size (defaults to 20)
     * @return 200 OK with Page of TransactionResponse
     */
    @GetMapping("/me")
    public ResponseEntity<Page<TransactionResponse>> getMyTransactionHistory(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String accountNumber,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required.");
        }
        Page<TransactionResponse> history = transactionService.getTransactionHistory(principal, accountNumber, page, size);
        return ResponseEntity.ok(history);
    }

    /**
     * Retrieves details for a specific transaction by ID or reference, enforcing ownership.
     *
     * @param transactionId transaction ID or reference
     * @param principal authenticated user principal
     * @return 200 OK with TransactionResponse
     */
    @GetMapping("/{transactionId}")
    public ResponseEntity<TransactionResponse> getTransactionDetails(
            @PathVariable String transactionId,
            @AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required.");
        }
        TransactionResponse response = transactionService.getTransactionDetails(transactionId, principal);
        return ResponseEntity.ok(response);
    }
}
