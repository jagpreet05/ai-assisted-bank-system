package com.bankingsystem.banksystem.service;

import com.bankingsystem.banksystem.dto.TransferRequest;
import com.bankingsystem.banksystem.dto.TransferResponse;
import com.bankingsystem.banksystem.entity.Account;
import com.bankingsystem.banksystem.entity.Customer;
import com.bankingsystem.banksystem.entity.Transaction;
import com.bankingsystem.banksystem.exception.AccountNotEligibleException;
import com.bankingsystem.banksystem.exception.InsufficientFundsException;
import com.bankingsystem.banksystem.exception.InvalidCustomerStateException;
import com.bankingsystem.banksystem.exception.InvalidTransferException;
import com.bankingsystem.banksystem.exception.ResourceNotFoundException;
import com.bankingsystem.banksystem.repository.AccountRepository;
import com.bankingsystem.banksystem.repository.TransactionRepository;
import com.bankingsystem.banksystem.security.UserPrincipal;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

/**
 * Service managing money transfer operations with strict concurrency control and money safety.
 *
 * <p>Enforces:
 * <ul>
 *   <li>Customer identity derived strictly from verified JWT {@link UserPrincipal}.</li>
 *   <li>Amount strictly greater than zero with maximum 2 decimal places.</li>
 *   <li>Sender and recipient account existence, distinctness, and eligibility (ACTIVE status).</li>
 *   <li>Customer ownership of sending account (or ADMIN privilege).</li>
 *   <li>Sender and recipient customer onboarding approval (APPROVED status).</li>
 *   <li>Sufficient balance verification.</li>
 *   <li>Pessimistic row locking in consistent ascending account ID order to eliminate database deadlocks.</li>
 *   <li>Atomic debit, credit, and immutable ledger persistence under {@code @Transactional}.</li>
 * </ul>
 */
@Service
public class TransferService {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;

    public TransferService(AccountRepository accountRepository,
                           TransactionRepository transactionRepository) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
    }

    /**
     * Executes a fund transfer atomically between two bank accounts.
     *
     * @param request transfer details
     * @param principal authenticated user principal
     * @return TransferResponse containing the persisted transaction reference and details
     */
    @Transactional
    public TransferResponse transfer(TransferRequest request, UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to execute a transfer.");
        }

        // 1. Validate Amount
        BigDecimal amount = request.getAmount();
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidTransferException("Transfer amount must be strictly greater than zero.");
        }
        if (amount.scale() > 2) {
            throw new InvalidTransferException("Transfer amount cannot have more than 2 decimal places.");
        }
        amount = amount.setScale(2, RoundingMode.UNNECESSARY);

        // 2. Resolve Sender Account
        Account initialSourceAccount = resolveSourceAccount(request.getSourceAccountNumber(), principal);

        // 3. Resolve Recipient Account
        String recipientAccountNumber = request.getRecipientAccountNumber() != null
                ? request.getRecipientAccountNumber().trim()
                : null;
        if (recipientAccountNumber == null || recipientAccountNumber.isEmpty()) {
            throw new InvalidTransferException("Recipient account number is required.");
        }

        Account initialRecipientAccount = accountRepository.findByAccountNumber(recipientAccountNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Recipient account not found with account number: " + recipientAccountNumber));

        // 4. Reject Self-Transfer
        if (initialSourceAccount.getAccountId().equals(initialRecipientAccount.getAccountId()) ||
                initialSourceAccount.getAccountNumber().equals(initialRecipientAccount.getAccountNumber())) {
            throw new InvalidTransferException("Cannot transfer funds to the same account.");
        }

        // 5. Concurrency Control: Acquire Pessimistic Locks in Consistent Global Order (by account ID)
        Long sourceId = initialSourceAccount.getAccountId();
        Long destId = initialRecipientAccount.getAccountId();

        Long firstId = sourceId < destId ? sourceId : destId;
        Long secondId = sourceId < destId ? destId : sourceId;

        Account lockedFirst = accountRepository.findByIdForUpdate(firstId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with ID: " + firstId));
        Account lockedSecond = accountRepository.findByIdForUpdate(secondId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with ID: " + secondId));

        Account lockedSource = sourceId.equals(firstId) ? lockedFirst : lockedSecond;
        Account lockedRecipient = destId.equals(firstId) ? lockedFirst : lockedSecond;

        // 6. Validate Eligibility and Statuses of Locked Accounts & Customers
        validateAccountAndCustomerEligibility(lockedSource, lockedRecipient, principal);

        // 7. Verify Sufficient Balance
        if (lockedSource.getBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException(
                    "Insufficient funds. Current balance: " + lockedSource.getBalance() + ", transfer amount: " + amount
            );
        }

        // 8. Execute Balances Update (Debit and Credit)
        BigDecimal newSourceBalance = lockedSource.getBalance().subtract(amount).setScale(2, RoundingMode.UNNECESSARY);
        BigDecimal newRecipientBalance = lockedRecipient.getBalance().add(amount).setScale(2, RoundingMode.UNNECESSARY);

        lockedSource.setBalance(newSourceBalance);
        lockedRecipient.setBalance(newRecipientBalance);

        accountRepository.save(lockedSource);
        accountRepository.save(lockedRecipient);

        // 9. Persist Ledger Transaction Record
        String transactionReference = "TXN-" + UUID.randomUUID().toString();
        Transaction transaction = new Transaction(
                transactionReference,
                lockedSource,
                lockedRecipient,
                amount,
                Transaction.TransactionStatus.SUCCESS,
                request.getDescription() != null ? request.getDescription().trim() : null
        );

        Transaction savedTransaction = transactionRepository.save(transaction);

        return TransferResponse.fromEntity(savedTransaction);
    }

    /**
     * Resolves the source account from either explicit request or the customer's sole active account.
     */
    private Account resolveSourceAccount(String sourceAccountNumber, UserPrincipal principal) {
        if (sourceAccountNumber != null && !sourceAccountNumber.trim().isEmpty()) {
            String trimmedNumber = sourceAccountNumber.trim();
            Account account = accountRepository.findByAccountNumber(trimmedNumber)
                    .orElseThrow(() -> new ResourceNotFoundException("Source account not found with account number: " + trimmedNumber));

            Long ownerCustomerId = account.getCustomer() != null ? account.getCustomer().getCustomerId() : null;
            if (principal.getRole() != Customer.Role.ADMIN &&
                    (ownerCustomerId == null || !ownerCustomerId.equals(principal.getCustomerId()))) {
                throw new AccessDeniedException("Access denied: you do not own the source account specified.");
            }
            return account;
        }

        // Caller did not specify sourceAccountNumber: resolve from authenticated customer's accounts
        List<Account> accounts = accountRepository.findByCustomerCustomerId(principal.getCustomerId());
        List<Account> activeAccounts = accounts.stream()
                .filter(a -> a.getStatus() == Account.AccountStatus.ACTIVE)
                .toList();

        if (activeAccounts.isEmpty()) {
            throw new InvalidCustomerStateException("No active account found for authenticated customer to transfer from.");
        }

        if (activeAccounts.size() > 1) {
            throw new InvalidTransferException(
                    "Multiple active accounts found. Please explicitly specify 'sourceAccountNumber' to select the sending account."
            );
        }

        return activeAccounts.get(0);
    }

    /**
     * Validates account lifecycle statuses and customer onboarding statuses.
     */
    private void validateAccountAndCustomerEligibility(Account sourceAccount,
                                                       Account recipientAccount,
                                                       UserPrincipal principal) {
        // Ownership re-check on locked source account for non-admin
        Long sourceOwnerId = sourceAccount.getCustomer() != null ? sourceAccount.getCustomer().getCustomerId() : null;
        if (principal.getRole() != Customer.Role.ADMIN &&
                (sourceOwnerId == null || !sourceOwnerId.equals(principal.getCustomerId()))) {
            throw new AccessDeniedException("Access denied: you cannot transfer from an account you do not own.");
        }

        // Source Account Status
        if (sourceAccount.getStatus() != Account.AccountStatus.ACTIVE) {
            throw new AccountNotEligibleException("Source account is not active (status: " + sourceAccount.getStatus() + ").");
        }

        // Recipient Account Status
        if (recipientAccount.getStatus() != Account.AccountStatus.ACTIVE) {
            throw new AccountNotEligibleException("Recipient account is not active (status: " + recipientAccount.getStatus() + ").");
        }

        // Source Customer Status
        Customer sourceCustomer = sourceAccount.getCustomer();
        if (sourceCustomer == null || sourceCustomer.getOnboardingStatus() != Customer.OnboardingStatus.APPROVED) {
            throw new InvalidCustomerStateException("Sender customer is not approved.");
        }

        // Recipient Customer Status
        Customer recipientCustomer = recipientAccount.getCustomer();
        if (recipientCustomer == null || recipientCustomer.getOnboardingStatus() != Customer.OnboardingStatus.APPROVED) {
            throw new InvalidCustomerStateException("Recipient customer is not approved.");
        }
    }
}
