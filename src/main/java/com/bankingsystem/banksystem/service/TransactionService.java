package com.bankingsystem.banksystem.service;

import com.bankingsystem.banksystem.dto.TransactionResponse;
import com.bankingsystem.banksystem.entity.Account;
import com.bankingsystem.banksystem.entity.Customer;
import com.bankingsystem.banksystem.entity.Transaction;
import com.bankingsystem.banksystem.exception.TransactionNotFoundException;
import com.bankingsystem.banksystem.repository.AccountRepository;
import com.bankingsystem.banksystem.repository.TransactionRepository;
import com.bankingsystem.banksystem.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;

/**
 * Service managing transaction history retrieval with customer ownership protection.
 */
@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;

    public TransactionService(TransactionRepository transactionRepository,
                              AccountRepository accountRepository) {
        this.transactionRepository = transactionRepository;
        this.accountRepository = accountRepository;
    }

    /**
     * Retrieves transaction history for the authenticated customer.
     *
     * @param principal authenticated user principal
     * @param accountNumber optional account filter
     * @param page zero-based page number
     * @param size page size (maximum 100)
     * @return Page of TransactionResponse
     */
    @Transactional(readOnly = true)
    public Page<TransactionResponse> getTransactionHistory(UserPrincipal principal,
                                                          String accountNumber,
                                                          int page,
                                                          int size) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required.");
        }

        int effectiveSize = Math.min(Math.max(1, size), 100);
        int effectivePage = Math.max(0, page);
        Pageable pageable = PageRequest.of(effectivePage, effectiveSize, Sort.by(Sort.Direction.DESC, "createdAt"));

        Long customerId = principal.getCustomerId();

        // If an account number filter is specified
        if (accountNumber != null && !accountNumber.trim().isEmpty()) {
            Account account = accountRepository.findByAccountNumber(accountNumber.trim())
                    .orElseThrow(() -> new TransactionNotFoundException("Account not found with number: " + accountNumber.trim()));

            Long accountOwnerId = account.getCustomer() != null ? account.getCustomer().getCustomerId() : null;
            if (principal.getRole() != Customer.Role.ADMIN &&
                    (accountOwnerId == null || !accountOwnerId.equals(customerId))) {
                throw new AccessDeniedException("Access denied: you do not own the account specified.");
            }

            return transactionRepository.findByAccountId(account.getAccountId(), pageable)
                    .map(tx -> TransactionResponse.fromEntityForCustomer(tx, customerId));
        }

        // List all accounts for this customer
        List<Account> accounts = accountRepository.findByCustomerCustomerId(customerId);
        if (accounts.isEmpty()) {
            return Page.empty(pageable);
        }

        List<Long> accountIds = accounts.stream().map(Account::getAccountId).toList();
        return transactionRepository.findByAccountIds(accountIds, pageable)
                .map(tx -> TransactionResponse.fromEntityForCustomer(tx, customerId));
    }

    /**
     * Retrieves details for a specific transaction by numeric ID or reference string.
     * Enforces ownership so that a customer may only view transactions involving their accounts.
     *
     * @param identifier transaction ID (numeric) or reference string
     * @param principal authenticated user principal
     * @return TransactionResponse
     */
    @Transactional(readOnly = true)
    public TransactionResponse getTransactionDetails(String identifier, UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required.");
        }

        Transaction transaction;
        try {
            Long numericId = Long.parseLong(identifier.trim());
            transaction = transactionRepository.findById(numericId)
                    .orElseGet(() -> transactionRepository.findByTransactionReference(identifier.trim())
                            .orElseThrow(() -> new TransactionNotFoundException("Transaction not found with identifier: " + identifier)));
        } catch (NumberFormatException ex) {
            transaction = transactionRepository.findByTransactionReference(identifier.trim())
                    .orElseThrow(() -> new TransactionNotFoundException("Transaction not found with identifier: " + identifier));
        }

        Long sourceCustomerId = transaction.getSourceAccount().getCustomer() != null
                ? transaction.getSourceAccount().getCustomer().getCustomerId()
                : null;
        Long destCustomerId = transaction.getDestinationAccount().getCustomer() != null
                ? transaction.getDestinationAccount().getCustomer().getCustomerId()
                : null;

        Long customerId = principal.getCustomerId();
        boolean isOwner = (customerId != null) && (customerId.equals(sourceCustomerId) || customerId.equals(destCustomerId));

        if (principal.getRole() != Customer.Role.ADMIN && !isOwner) {
            throw new AccessDeniedException("Access denied: you do not have permission to view this transaction.");
        }

        return TransactionResponse.fromEntityForCustomer(transaction, customerId);
    }
}
