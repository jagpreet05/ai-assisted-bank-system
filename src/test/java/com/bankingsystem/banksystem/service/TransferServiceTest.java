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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransferServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @InjectMocks
    private TransferService transferService;

    private Customer senderCustomer;
    private Customer recipientCustomer;
    private Account senderAccount;
    private Account recipientAccount;
    private UserPrincipal senderPrincipal;

    @BeforeEach
    void setUp() {
        senderCustomer = new Customer("Alice Smith", "alice@example.com", "hash", "1234567890", Customer.OnboardingStatus.APPROVED, Customer.Role.CUSTOMER);
        senderCustomer.setCustomerId(1L);

        recipientCustomer = new Customer("Bob Jones", "bob@example.com", "hash", "0987654321", Customer.OnboardingStatus.APPROVED, Customer.Role.CUSTOMER);
        recipientCustomer.setCustomerId(2L);

        senderAccount = new Account(senderCustomer, "100000000001", Account.AccountType.SAVINGS, new BigDecimal("500.00"), Account.AccountStatus.ACTIVE);
        senderAccount.setAccountId(10L); // account_id = 10

        recipientAccount = new Account(recipientCustomer, "100000000002", Account.AccountType.SAVINGS, new BigDecimal("100.00"), Account.AccountStatus.ACTIVE);
        recipientAccount.setAccountId(20L); // account_id = 20

        senderPrincipal = new UserPrincipal(1L, "alice@example.com", "hash", Customer.Role.CUSTOMER, Customer.OnboardingStatus.APPROVED);
    }

    private void mockPessimisticLocks(Account source, Account destination) {
        Long firstId = source.getAccountId() < destination.getAccountId() ? source.getAccountId() : destination.getAccountId();
        Long secondId = source.getAccountId() < destination.getAccountId() ? destination.getAccountId() : source.getAccountId();

        when(accountRepository.findByIdForUpdate(firstId))
                .thenReturn(Optional.of(firstId.equals(source.getAccountId()) ? source : destination));
        when(accountRepository.findByIdForUpdate(secondId))
                .thenReturn(Optional.of(secondId.equals(source.getAccountId()) ? source : destination));
    }

    @Test
    @DisplayName("Successful transfer debits sender, credits recipient, and persists ledger record")
    void transfer_Successful() {
        TransferRequest request = new TransferRequest("100000000002", new BigDecimal("150.00"), "Lunch payment");

        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of(senderAccount));
        when(accountRepository.findByAccountNumber("100000000002")).thenReturn(Optional.of(recipientAccount));
        mockPessimisticLocks(senderAccount, recipientAccount);

        when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> {
            Transaction tx = invocation.getArgument(0);
            tx.setTransactionId(101L);
            return tx;
        });

        TransferResponse response = transferService.transfer(request, senderPrincipal);

        assertThat(response).isNotNull();
        assertThat(response.getAmount()).isEqualByComparingTo("150.00");
        assertThat(response.getSourceAccountNumber()).isEqualTo("100000000001");
        assertThat(response.getDestinationAccountNumber()).isEqualTo("100000000002");
        assertThat(response.getStatus()).isEqualTo("SUCCESS");

        assertThat(senderAccount.getBalance()).isEqualByComparingTo("350.00");
        assertThat(recipientAccount.getBalance()).isEqualByComparingTo("250.00");

        verify(accountRepository).save(senderAccount);
        verify(accountRepository).save(recipientAccount);
        verify(transactionRepository).save(any(Transaction.class));
    }

    @Test
    @DisplayName("Pessimistic write locks are acquired in consistent ascending ID order to prevent deadlocks")
    void transfer_AcquiresLocksInAscendingAccountIdOrder() {
        // Swap IDs so recipientId < senderId
        senderAccount.setAccountId(50L);
        recipientAccount.setAccountId(25L);

        TransferRequest request = new TransferRequest("100000000002", new BigDecimal("50.00"), "Lock ordering test");

        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of(senderAccount));
        when(accountRepository.findByAccountNumber("100000000002")).thenReturn(Optional.of(recipientAccount));

        when(accountRepository.findByIdForUpdate(25L)).thenReturn(Optional.of(recipientAccount));
        when(accountRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(senderAccount));

        when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> invocation.getArgument(0));

        transferService.transfer(request, senderPrincipal);

        InOrder inOrder = inOrder(accountRepository);
        inOrder.verify(accountRepository).findByIdForUpdate(25L);
        inOrder.verify(accountRepository).findByIdForUpdate(50L);
    }

    @Test
    @DisplayName("Transfer is rejected when sender has insufficient funds")
    void transfer_InsufficientFunds_ThrowsException() {
        TransferRequest request = new TransferRequest("100000000002", new BigDecimal("600.00"), "Exceeds balance");

        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of(senderAccount));
        when(accountRepository.findByAccountNumber("100000000002")).thenReturn(Optional.of(recipientAccount));
        mockPessimisticLocks(senderAccount, recipientAccount);

        assertThatThrownBy(() -> transferService.transfer(request, senderPrincipal))
                .isInstanceOf(InsufficientFundsException.class)
                .hasMessageContaining("Insufficient funds");

        verify(transactionRepository, never()).save(any());
        assertThat(senderAccount.getBalance()).isEqualByComparingTo("500.00");
        assertThat(recipientAccount.getBalance()).isEqualByComparingTo("100.00");
    }

    @Test
    @DisplayName("Transfer is rejected when amount is zero or negative")
    void transfer_NonPositiveAmount_ThrowsException() {
        TransferRequest zeroRequest = new TransferRequest("100000000002", BigDecimal.ZERO, "Zero transfer");

        assertThatThrownBy(() -> transferService.transfer(zeroRequest, senderPrincipal))
                .isInstanceOf(InvalidTransferException.class)
                .hasMessageContaining("strictly greater than zero");

        TransferRequest negativeRequest = new TransferRequest("100000000002", new BigDecimal("-10.00"), "Negative");
        assertThatThrownBy(() -> transferService.transfer(negativeRequest, senderPrincipal))
                .isInstanceOf(InvalidTransferException.class)
                .hasMessageContaining("strictly greater than zero");
    }

    @Test
    @DisplayName("Transfer is rejected when amount has more than 2 decimal places")
    void transfer_InvalidScale_ThrowsException() {
        TransferRequest request = new TransferRequest("100000000002", new BigDecimal("10.555"), "Invalid scale");

        assertThatThrownBy(() -> transferService.transfer(request, senderPrincipal))
                .isInstanceOf(InvalidTransferException.class)
                .hasMessageContaining("more than 2 decimal places");
    }

    @Test
    @DisplayName("Self-transfer to the same account is rejected")
    void transfer_SelfTransfer_ThrowsException() {
        TransferRequest request = new TransferRequest("100000000001", "100000000001", new BigDecimal("50.00"), "Self transfer");

        when(accountRepository.findByAccountNumber("100000000001")).thenReturn(Optional.of(senderAccount));

        assertThatThrownBy(() -> transferService.transfer(request, senderPrincipal))
                .isInstanceOf(InvalidTransferException.class)
                .hasMessageContaining("Cannot transfer funds to the same account");
    }

    @Test
    @DisplayName("Transfer is rejected when recipient account does not exist")
    void transfer_RecipientNotFound_ThrowsException() {
        TransferRequest request = new TransferRequest("999999999999", new BigDecimal("50.00"), "Nonexistent recipient");

        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of(senderAccount));
        when(accountRepository.findByAccountNumber("999999999999")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> transferService.transfer(request, senderPrincipal))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Recipient account not found");
    }

    @Test
    @DisplayName("Transfer is rejected when sender account is FROZEN")
    void transfer_SenderAccountFrozen_ThrowsException() {
        senderAccount.setStatus(Account.AccountStatus.FROZEN);
        TransferRequest request = new TransferRequest("100000000001", "100000000002", new BigDecimal("50.00"), "Frozen sender");

        when(accountRepository.findByAccountNumber("100000000001")).thenReturn(Optional.of(senderAccount));
        when(accountRepository.findByAccountNumber("100000000002")).thenReturn(Optional.of(recipientAccount));
        mockPessimisticLocks(senderAccount, recipientAccount);

        assertThatThrownBy(() -> transferService.transfer(request, senderPrincipal))
                .isInstanceOf(AccountNotEligibleException.class)
                .hasMessageContaining("Source account is not active");
    }

    @Test
    @DisplayName("Transfer is rejected when recipient account is CLOSED")
    void transfer_RecipientAccountClosed_ThrowsException() {
        recipientAccount.setStatus(Account.AccountStatus.CLOSED);
        TransferRequest request = new TransferRequest("100000000002", new BigDecimal("50.00"), "Closed recipient");

        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of(senderAccount));
        when(accountRepository.findByAccountNumber("100000000002")).thenReturn(Optional.of(recipientAccount));
        mockPessimisticLocks(senderAccount, recipientAccount);

        assertThatThrownBy(() -> transferService.transfer(request, senderPrincipal))
                .isInstanceOf(AccountNotEligibleException.class)
                .hasMessageContaining("Recipient account is not active");
    }

    @Test
    @DisplayName("Transfer is rejected when sender customer is not APPROVED")
    void transfer_SenderCustomerPending_ThrowsException() {
        senderCustomer.setOnboardingStatus(Customer.OnboardingStatus.PENDING);
        TransferRequest request = new TransferRequest("100000000002", new BigDecimal("50.00"), "Pending sender");

        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of(senderAccount));
        when(accountRepository.findByAccountNumber("100000000002")).thenReturn(Optional.of(recipientAccount));
        mockPessimisticLocks(senderAccount, recipientAccount);

        assertThatThrownBy(() -> transferService.transfer(request, senderPrincipal))
                .isInstanceOf(InvalidCustomerStateException.class)
                .hasMessageContaining("Sender customer is not approved");
    }

    @Test
    @DisplayName("Customer cannot transfer using another customer's source account")
    void transfer_OtherCustomerSourceAccount_ThrowsAccessDenied() {
        // Alice attempts to explicitly specify Bob's account as source
        TransferRequest request = new TransferRequest("100000000002", "100000000001", new BigDecimal("50.00"), "Unauthorized source");

        when(accountRepository.findByAccountNumber("100000000002")).thenReturn(Optional.of(recipientAccount));

        assertThatThrownBy(() -> transferService.transfer(request, senderPrincipal))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Access denied: you do not own the source account");
    }

    @Test
    @DisplayName("Transfer requires explicit source account if customer has multiple active accounts")
    void transfer_MultipleActiveAccountsWithoutSource_ThrowsException() {
        Account secondAccount = new Account(senderCustomer, "100000000003", Account.AccountType.SAVINGS, new BigDecimal("200.00"), Account.AccountStatus.ACTIVE);
        secondAccount.setAccountId(30L);

        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of(senderAccount, secondAccount));

        TransferRequest request = new TransferRequest(null, "100000000002", new BigDecimal("50.00"), "Multiple accounts");

        assertThatThrownBy(() -> transferService.transfer(request, senderPrincipal))
                .isInstanceOf(InvalidTransferException.class)
                .hasMessageContaining("Multiple active accounts found");
    }
}
