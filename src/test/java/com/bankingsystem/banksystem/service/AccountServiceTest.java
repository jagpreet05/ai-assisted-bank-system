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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private CustomerService customerService;

    @Mock
    private TransactionRepository transactionRepository;

    private AccountService accountService;

    private Customer approvedCustomer;
    private UserPrincipal customerPrincipal;
    private UserPrincipal adminPrincipal;

    @BeforeEach
    void setUp() {
        accountService = new AccountService(accountRepository, customerService, transactionRepository);

        approvedCustomer = new Customer(
                "Diana Prince",
                "diana@example.com",
                "hash",
                null,
                Customer.OnboardingStatus.APPROVED,
                Customer.Role.CUSTOMER
        );
        approvedCustomer.setCustomerId(1L);

        customerPrincipal = new UserPrincipal(1L, "diana@example.com", "hash", Customer.Role.CUSTOMER, Customer.OnboardingStatus.APPROVED);
        adminPrincipal = new UserPrincipal(99L, "admin@bank.com", "hash", Customer.Role.ADMIN, Customer.OnboardingStatus.APPROVED);
    }

    @Test
    @DisplayName("createAccount automatically credits exactly ₹1,000 welcome bonus and records WELCOME_BONUS transaction")
    void createAccount_SucceedsWithWelcomeCredit() {
        when(customerService.getCustomerEntity(1L)).thenReturn(approvedCustomer);
        when(accountRepository.existsByAccountNumber(anyString())).thenReturn(false);
        when(accountRepository.save(any(Account.class))).thenAnswer(i -> {
            Account acc = i.getArgument(0);
            acc.setAccountId(10L);
            acc.setCreatedAt(Instant.now());
            acc.setUpdatedAt(Instant.now());
            return acc;
        });

        AccountCreateRequest request = new AccountCreateRequest(1L, Account.AccountType.SAVINGS);
        AccountResponse response = accountService.createAccount(request, customerPrincipal);

        assertThat(response).isNotNull();
        assertThat(response.getBalance()).isEqualByComparingTo("1000.00");
        assertThat(response.getAccountType()).isEqualTo(Account.AccountType.SAVINGS);
        assertThat(response.getStatus()).isEqualTo(Account.AccountStatus.ACTIVE);
        assertThat(response.getAccountNumber()).matches("^10\\d{10}$");

        // Verify account saved with ₹1,000.00
        ArgumentCaptor<Account> accountCaptor = ArgumentCaptor.forClass(Account.class);
        verify(accountRepository).save(accountCaptor.capture());
        Account savedAccount = accountCaptor.getValue();
        assertThat(savedAccount.getBalance()).isEqualByComparingTo("1000.00");

        // Verify welcome bonus ledger record
        ArgumentCaptor<Transaction> txCaptor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository).save(txCaptor.capture());
        Transaction savedTx = txCaptor.getValue();
        assertThat(savedTx.getTransactionReference()).isEqualTo("WB-" + response.getAccountNumber());
        assertThat(savedTx.getSourceAccount()).isNull();
        assertThat(savedTx.getDestinationAccount()).isEqualTo(savedAccount);
        assertThat(savedTx.getAmount()).isEqualByComparingTo("1000.00");
        assertThat(savedTx.getTransactionType()).isEqualTo(Transaction.TransactionType.WELCOME_BONUS);
        assertThat(savedTx.getStatus()).isEqualTo(Transaction.TransactionStatus.SUCCESS);
    }

    @Test
    @DisplayName("Failed ledger persistence rolls back account creation and credit")
    void createAccount_FailedLedgerPersistence_ThrowsException() {
        when(customerService.getCustomerEntity(1L)).thenReturn(approvedCustomer);
        when(accountRepository.existsByAccountNumber(anyString())).thenReturn(false);
        when(accountRepository.save(any(Account.class))).thenAnswer(i -> i.getArgument(0));

        // Simulate database constraint error on transaction persistence
        when(transactionRepository.save(any(Transaction.class)))
                .thenThrow(new DataIntegrityViolationException("Database constraint failure"));

        AccountCreateRequest request = new AccountCreateRequest(1L, Account.AccountType.SAVINGS);

        assertThatThrownBy(() -> accountService.createAccount(request, customerPrincipal))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("Database constraint failure");
    }

    @Test
    @DisplayName("createAccount throws AccessDeniedException when customer tries to create account for someone else")
    void createAccount_FailsWhenTargetingAnotherCustomer() {
        AccountCreateRequest request = new AccountCreateRequest(2L, Account.AccountType.SAVINGS);

        assertThatThrownBy(() -> accountService.createAccount(request, customerPrincipal))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("cannot create accounts for another customer");

        verify(accountRepository, never()).save(any());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("createAccount throws InvalidCustomerStateException for PENDING customer without funding")
    void createAccount_FailsForPendingCustomer() {
        Customer pendingCustomer = new Customer("Pending", "pending@example.com", "hash", null, Customer.OnboardingStatus.PENDING, Customer.Role.CUSTOMER);
        pendingCustomer.setCustomerId(2L);
        UserPrincipal pendingPrincipal = new UserPrincipal(2L, "pending@example.com", "hash", Customer.Role.CUSTOMER, Customer.OnboardingStatus.PENDING);

        when(customerService.getCustomerEntity(2L)).thenReturn(pendingCustomer);

        AccountCreateRequest request = new AccountCreateRequest(2L, Account.AccountType.SAVINGS);

        assertThatThrownBy(() -> accountService.createAccount(request, pendingPrincipal))
                .isInstanceOf(InvalidCustomerStateException.class)
                .hasMessageContaining("PENDING");

        verify(accountRepository, never()).save(any());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("createAccount throws InvalidCustomerStateException for REJECTED customer without funding")
    void createAccount_FailsForRejectedCustomer() {
        Customer rejectedCustomer = new Customer("Rejected", "rejected@example.com", "hash", null, Customer.OnboardingStatus.REJECTED, Customer.Role.CUSTOMER);
        rejectedCustomer.setCustomerId(3L);
        UserPrincipal rejectedPrincipal = new UserPrincipal(3L, "rejected@example.com", "hash", Customer.Role.CUSTOMER, Customer.OnboardingStatus.REJECTED);

        when(customerService.getCustomerEntity(3L)).thenReturn(rejectedCustomer);

        AccountCreateRequest request = new AccountCreateRequest(3L, Account.AccountType.SAVINGS);

        assertThatThrownBy(() -> accountService.createAccount(request, rejectedPrincipal))
                .isInstanceOf(InvalidCustomerStateException.class)
                .hasMessageContaining("REJECTED");

        verify(accountRepository, never()).save(any());
        verify(transactionRepository, never()).save(any());
    }

    // =========================================================================
    // ADMIN Deposit Tests
    // =========================================================================

    @Test
    @DisplayName("ADMIN deposit succeeds, updates balance, and persists DEPOSIT transaction")
    void deposit_SucceedsForAdmin() {
        Account targetAccount = new Account(approvedCustomer, "109089141190", Account.AccountType.SAVINGS, new BigDecimal("0.00"), Account.AccountStatus.ACTIVE);
        targetAccount.setAccountId(100L);

        when(accountRepository.findByAccountNumber("109089141190")).thenReturn(Optional.of(targetAccount));
        when(accountRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(targetAccount));

        DepositRequest request = new DepositRequest(new BigDecimal("500.00"), "Demo funding");

        DepositResponse response = accountService.deposit("109089141190", request, adminPrincipal);

        assertThat(response).isNotNull();
        assertThat(response.getAccountNumber()).isEqualTo("109089141190");
        assertThat(response.getDepositedAmount()).isEqualByComparingTo("500.00");
        assertThat(response.getUpdatedBalance()).isEqualByComparingTo("500.00");
        assertThat(response.getTransactionReference()).startsWith("DEP-");

        assertThat(targetAccount.getBalance()).isEqualByComparingTo("500.00");
        verify(accountRepository).save(targetAccount);

        ArgumentCaptor<Transaction> txCaptor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository).save(txCaptor.capture());
        Transaction depositTx = txCaptor.getValue();
        assertThat(depositTx.getTransactionType()).isEqualTo(Transaction.TransactionType.DEPOSIT);
        assertThat(depositTx.getSourceAccount()).isNull();
        assertThat(depositTx.getDestinationAccount()).isEqualTo(targetAccount);
        assertThat(depositTx.getAmount()).isEqualByComparingTo("500.00");
    }

    @Test
    @DisplayName("CUSTOMER role is rejected from executing deposit with 403 AccessDeniedException")
    void deposit_FailsForCustomerRole() {
        DepositRequest request = new DepositRequest(new BigDecimal("500.00"), "Self deposit");

        assertThatThrownBy(() -> accountService.deposit("109089141190", request, customerPrincipal))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("only administrators may execute account deposits");

        verify(accountRepository, never()).save(any());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("Unauthenticated request is rejected from executing deposit")
    void deposit_FailsForUnauthenticated() {
        DepositRequest request = new DepositRequest(new BigDecimal("500.00"), "Anonymous deposit");

        assertThatThrownBy(() -> accountService.deposit("109089141190", request, null))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Deposit is rejected when amount is zero, negative, or invalid scale")
    void deposit_InvalidAmount_ThrowsException() {
        DepositRequest zeroRequest = new DepositRequest(BigDecimal.ZERO, "Zero");
        assertThatThrownBy(() -> accountService.deposit("109089141190", zeroRequest, adminPrincipal))
                .isInstanceOf(InvalidTransferException.class)
                .hasMessageContaining("strictly greater than zero");

        DepositRequest negativeRequest = new DepositRequest(new BigDecimal("-50.00"), "Negative");
        assertThatThrownBy(() -> accountService.deposit("109089141190", negativeRequest, adminPrincipal))
                .isInstanceOf(InvalidTransferException.class)
                .hasMessageContaining("strictly greater than zero");

        DepositRequest invalidScaleRequest = new DepositRequest(new BigDecimal("100.555"), "3 decimals");
        assertThatThrownBy(() -> accountService.deposit("109089141190", invalidScaleRequest, adminPrincipal))
                .isInstanceOf(InvalidTransferException.class)
                .hasMessageContaining("more than 2 decimal places");

        DepositRequest limitExceededRequest = new DepositRequest(new BigDecimal("10000000.01"), "Exceeds max");
        assertThatThrownBy(() -> accountService.deposit("109089141190", limitExceededRequest, adminPrincipal))
                .isInstanceOf(InvalidTransferException.class)
                .hasMessageContaining("exceeds maximum allowable limit");
    }

    @Test
    @DisplayName("Deposit is rejected when account is FROZEN")
    void deposit_FailsForFrozenAccount() {
        Account frozenAccount = new Account(approvedCustomer, "109089141190", Account.AccountType.SAVINGS, new BigDecimal("100.00"), Account.AccountStatus.FROZEN);
        frozenAccount.setAccountId(100L);

        when(accountRepository.findByAccountNumber("109089141190")).thenReturn(Optional.of(frozenAccount));
        when(accountRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(frozenAccount));

        DepositRequest request = new DepositRequest(new BigDecimal("50.00"), "To frozen");

        assertThatThrownBy(() -> accountService.deposit("109089141190", request, adminPrincipal))
                .isInstanceOf(AccountNotEligibleException.class)
                .hasMessageContaining("account is not active");
    }

    @Test
    @DisplayName("Deposit is rejected when account owner is not APPROVED")
    void deposit_FailsForUnapprovedOwner() {
        Customer unapprovedOwner = new Customer("Pending", "p@example.com", "h", null, Customer.OnboardingStatus.PENDING);
        Account account = new Account(unapprovedOwner, "109089141190", Account.AccountType.SAVINGS, new BigDecimal("0.00"), Account.AccountStatus.ACTIVE);
        account.setAccountId(100L);

        when(accountRepository.findByAccountNumber("109089141190")).thenReturn(Optional.of(account));
        when(accountRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(account));

        DepositRequest request = new DepositRequest(new BigDecimal("50.00"), "To unapproved");

        assertThatThrownBy(() -> accountService.deposit("109089141190", request, adminPrincipal))
                .isInstanceOf(InvalidCustomerStateException.class)
                .hasMessageContaining("account owner is not approved");
    }

    @Test
    @DisplayName("Deposit throws ResourceNotFoundException when account does not exist")
    void deposit_AccountNotFound_ThrowsException() {
        when(accountRepository.findByAccountNumber("999999999999")).thenReturn(Optional.empty());

        DepositRequest request = new DepositRequest(new BigDecimal("50.00"), "Missing account");

        assertThatThrownBy(() -> accountService.deposit("999999999999", request, adminPrincipal))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Account not found");
    }

    // =========================================================================
    // Account Retrieval Tests
    // =========================================================================

    @Test
    @DisplayName("getAccountsByCustomerId rejects viewing other customer's accounts for non-admin")
    void getAccountsByCustomerId_ThrowsAccessDeniedForOtherCustomer() {
        assertThatThrownBy(() -> accountService.getAccountsByCustomerId(2L, customerPrincipal))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("you may only view your own accounts");
    }

    @Test
    @DisplayName("getAccountByAccountNumber rejects viewing other customer's account for non-admin")
    void getAccountByAccountNumber_ThrowsAccessDeniedForOtherCustomer() {
        Customer owner = new Customer("Other", "other@example.com", "hash", null, Customer.OnboardingStatus.APPROVED);
        owner.setCustomerId(2L);
        Account account = new Account(owner, "101111111111", Account.AccountType.SAVINGS, BigDecimal.ZERO, Account.AccountStatus.ACTIVE);

        when(accountRepository.findByAccountNumber("101111111111")).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> accountService.getAccountByAccountNumber("101111111111", customerPrincipal))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("you may only view your own account");
    }

    @Test
    @DisplayName("Admin can view any customer's account")
    void getAccountByAccountNumber_AdminAllowed() {
        Customer owner = new Customer("Customer", "cust@example.com", "hash", null, Customer.OnboardingStatus.APPROVED);
        owner.setCustomerId(2L);
        Account account = new Account(owner, "102222222222", Account.AccountType.SAVINGS, BigDecimal.ZERO, Account.AccountStatus.ACTIVE);

        when(accountRepository.findByAccountNumber("102222222222")).thenReturn(Optional.of(account));

        AccountResponse response = accountService.getAccountByAccountNumber("102222222222", adminPrincipal);
        assertThat(response).isNotNull();
        assertThat(response.getAccountNumber()).isEqualTo("102222222222");
    }
}
