package com.bankingsystem.banksystem.controller;

import com.bankingsystem.banksystem.dto.TransferRequest;
import com.bankingsystem.banksystem.dto.TransferResponse;
import com.bankingsystem.banksystem.security.UserPrincipal;
import com.bankingsystem.banksystem.service.TransferService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller exposing endpoints for executing fund transfers.
 */
@RestController
@RequestMapping("/api/transfers")
public class TransferController {

    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    /**
     * Executes an authenticated fund transfer between accounts.
     *
     * @param request transfer request payload
     * @param principal authenticated user principal derived from JWT
     * @return 201 Created with TransferResponse
     */
    @PostMapping
    public ResponseEntity<TransferResponse> executeTransfer(
            @Valid @RequestBody TransferRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to execute transfer.");
        }
        TransferResponse response = transferService.transfer(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
