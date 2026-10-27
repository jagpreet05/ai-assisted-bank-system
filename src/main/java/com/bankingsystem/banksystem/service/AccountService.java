package com.bankingsystem.banksystem.service;

import com.bankingsystem.banksystem.dto.AccountCreateRequest;
import com.bankingsystem.banksystem.dto.AccountResponse;
import com.bankingsystem.banksystem.dto.DepositRequest;
import com.bankingsystem.banksystem.dto.DepositResponse;
import com.bankingsystem.banksystem.entity.Account;
import com.bankingsystem.banksystem.entity.Customer;
import com.bankingsystem.banksystem.entity.Transaction;
import com.bankingsystem.banksystem.exception.AccountNotEligibleException;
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
import java.security.SecureRandom;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Service managing bank account creation, retrieval, and administrative deposits
 * with strict ownership, validation, and auditable ledger persistence.
 */
@Service
public class AccountService {

    public static final BigDecimal WELCOME_BONUS_AMOUNT = new BigDecimal("1000.00").setScale(2, RoundingMode.UNNECESSARY);
    public static final BigDecimal MAX_DEPOSIT_LIMIT = new BigDecimal("10000000.00").setScale(2, RoundingMode.UNNECESSARY);

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int MAX_ACCOUNT_NUMBER_ATTEMPTS = 10;

    private final AccountRepository accountRepository;
    private final CustomerService customerService;
    private final TransactionRepository transactionRepository;

    public AccountService(AccountRepository accountRepository,
                          CustomerService customerService,
                          TransactionRepository transactionRepository) {
        this.accountRepository = accountRepository;
        this.customerService = customerService;
        this.transactionRepository = transactionRepository;
    }

    /**
     * Creates a new bank account for an APPROVED customer and atomically credits ₹1,000.00 welcome bonus.
     *
     * <p>Enforces critical banking simulation invariants:
     * <ul>
     *   <li>Ownership: customer ID is derived from JWT principal; callers cannot create accounts for others.</li>
     *   <li>Only customers with {@link Customer.OnboardingStatus#APPROVED} may open accounts.</li>
     *   <li>Account numbers are securely generated on the server (12-digit format).</li>
     *   <li>Opening balance is automatically credited with ₹1,000.00 welcome bonus. Callers cannot alter this amount.</li>
     *   <li>A corresponding immutable WELCOME_BONUS transaction is recorded with a deterministic reference.</li>
     *   <li>All-or-nothing atomicity: failure to persist the ledger entry rolls back account creation.</li>
     *   <li>Account is initialized in ACTIVE status.</li>
     * </ul>
     *
     * @param request creation request
     * @param principal authenticated user principal
     * @return AccountResponse containing created account details
     * @throws AccessDeniedException if caller attempts to create an account for another customer
     * @throws InvalidCustomerStateException if the customer is not in APPROVED status
     * @throws ResourceNotFoundException if customer does not exist
     */
    @Transactional
    public AccountResponse createAccount(AccountCreateRequest request, UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to create account.");
        }

        Long targetCustomerId;
        if (principal.getRole() == Customer.Role.ADMIN) {
            targetCustomerId = request.getCustomerId() != null ? request.getCustomerId() : principal.getCustomerId();
        } else {
            if (request.getCustomerId() != null && !request.getCustomerId().equals(principal.getCustomerId())) {
                throw new AccessDeniedException("Access denied: you cannot create accounts for another customer.");
            }
            targetCustomerId = principal.getCustomerId();
        }

        Customer customer = customerService.getCustomerEntity(targetCustomerId);

        if (customer.getOnboardingStatus() != Customer.OnboardingStatus.APPROVED) {
            throw new InvalidCustomerStateException(
                    "Account creation is restricted to approved customers only. Current customer status is: "
                            + customer.getOnboardingStatus()
            );
        }

        Account.AccountType accountType = request.getAccountType() != null
                ? request.getAccountType()
                : Account.AccountType.SAVINGS;

        String accountNumber = generateUniqueAccountNumber();

        // Welcome credit of exactly ₹1,000.00; client cannot supply or alter this amount
        BigDecimal openingBalance = WELCOME_BONUS_AMOUNT;

        Account account = new Account(
                customer,
                accountNumber,
                accountType,
                openingBalance,
                Account.AccountStatus.ACTIVE
        );

        Account saved = accountRepository.save(account);

        // Record welcome bonus transaction in the ledger with deterministic reference for database uniqueness
        String welcomeRef = "WB-" + saved.getAccountNumber();
        Transaction welcomeTx = new Transaction(
                welcomeRef,
                null,
                saved,
                WELCOME_BONUS_AMOUNT,
                Transaction.TransactionStatus.SUCCESS,
                "Welcome bonus credit",
                Transaction.TransactionType.WELCOME_BONUS
        );
        transactionRepository.save(welcomeTx);

        return AccountResponse.fromEntity(saved);
    }

    /**
     * Executes an administrative deposit into an account, restricted strictly to users with ROLE_ADMIN.
     *
     * @param accountNumber target account number
     * @param request deposit request containing positive amount and optional memo
     * @param principal authenticated admin principal
     * @return DepositResponse containing confirmation and new balance
     */
    @Transactional
    public DepositResponse deposit(String accountNumber, DepositRequest request, UserPrincipal principal) {
        if (principal == null || principal.getRole() != Customer.Role.ADMIN) {
            throw new AccessDeniedException("Access denied: only administrators may execute account deposits.");
        }

        if (accountNumber == null || accountNumber.trim().isEmpty()) {
            throw new InvalidTransferException("Account number is required.");
        }

        if (request == null || request.getAmount() == null) {
            throw new InvalidTransferException("Deposit amount is required.");
        }

        BigDecimal amount = request.getAmount();
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidTransferException("Deposit amount must be strictly greater than zero.");
        }
        if (amount.scale() > 2) {
            throw new InvalidTransferException("Deposit amount cannot have more than 2 decimal places.");
        }
        if (amount.compareTo(MAX_DEPOSIT_LIMIT) > 0) {
            throw new InvalidTransferException("Deposit amount exceeds maximum allowable limit of ₹" + MAX_DEPOSIT_LIMIT);
        }
        amount = amount.setScale(2, RoundingMode.UNNECESSARY);

        Account initialAccount = accountRepository.findByAccountNumber(accountNumber.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with account number: " + accountNumber.trim()));

        // Acquire pessimistic write lock to prevent race conditions during balance updates
        Account lockedAccount = accountRepository.findByIdForUpdate(initialAccount.getAccountId())
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with ID: " + initialAccount.getAccountId()));

        if (lockedAccount.getStatus() != Account.AccountStatus.ACTIVE) {
            throw new AccountNotEligibleException("Deposit rejected: account is not active (status: " + lockedAccount.getStatus() + ").");
        }

        Customer owner = lockedAccount.getCustomer();
        if (owner == null || owner.getOnboardingStatus() != Customer.OnboardingStatus.APPROVED) {
            throw new InvalidCustomerStateException("Deposit rejected: account owner is not approved.");
        }

        BigDecimal updatedBalance = lockedAccount.getBalance().add(amount).setScale(2, RoundingMode.UNNECESSARY);
        lockedAccount.setBalance(updatedBalance);
        accountRepository.save(lockedAccount);

        String reference = "DEP-" + UUID.randomUUID().toString();
        Transaction depositTx = new Transaction(
                reference,
                null,
                lockedAccount,
                amount,
                Transaction.TransactionStatus.SUCCESS,
                request.getDescription() != null && !request.getDescription().trim().isEmpty()
                        ? request.getDescription().trim()
                        : "Admin deposit",
                Transaction.TransactionType.DEPOSIT
        );
        transactionRepository.save(depositTx);

        return new DepositResponse(
                reference,
                lockedAccount.getAccountNumber(),
                amount,
                updatedBalance,
                depositTx.getCreatedAt() != null ? depositTx.getCreatedAt() : Instant.now()
        );
    }

    /**
     * Retrieves all accounts belonging to a customer, enforcing ownership rules.
     *
     * @param customerId ID of target customer
     * @param principal authenticated user principal
     * @return list of account responses
     * @throws AccessDeniedException if a regular customer attempts to view another customer's accounts
     * @throws ResourceNotFoundException if customer does not exist
     */
    @Transactional(readOnly = true)
    public List<AccountResponse> getAccountsByCustomerId(Long customerId, UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required.");
        }

        if (principal.getRole() != Customer.Role.ADMIN && !principal.getCustomerId().equals(customerId)) {
            throw new AccessDeniedException("Access denied: you may only view your own accounts.");
        }

        // Verify customer existence
        customerService.getCustomerById(customerId);

        return accountRepository.findByCustomerCustomerId(customerId).stream()
                .map(AccountResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Retrieves account by unique account number, enforcing ownership rules.
     *
     * @param accountNumber unique account number
     * @param principal authenticated user principal
     * @return AccountResponse
     * @throws AccessDeniedException if a regular customer attempts to view another customer's account
     * @throws ResourceNotFoundException if account does not exist
     */
    @Transactional(readOnly = true)
    public AccountResponse getAccountByAccountNumber(String accountNumber, UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required.");
        }

        Account account = accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with account number: " + accountNumber));

        Long ownerCustomerId = account.getCustomer() != null ? account.getCustomer().getCustomerId() : null;
        if (principal.getRole() != Customer.Role.ADMIN &&
                (ownerCustomerId == null || !ownerCustomerId.equals(principal.getCustomerId()))) {
            throw new AccessDeniedException("Access denied: you may only view your own account.");
        }

        return AccountResponse.fromEntity(account);
    }

    /**
     * Generates a unique 12-digit account number starting with "10".
     */
    private String generateUniqueAccountNumber() {
        for (int attempt = 0; attempt < MAX_ACCOUNT_NUMBER_ATTEMPTS; attempt++) {
            long randomDigits = (long) (RANDOM.nextDouble() * 10_000_000_000L);
            String candidate = String.format("10%010d", randomDigits);

            if (!accountRepository.existsByAccountNumber(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Failed to generate a unique account number after multiple attempts.");
    }
}
