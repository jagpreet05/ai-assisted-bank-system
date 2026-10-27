package com.bankingsystem.banksystem.service;

import com.bankingsystem.banksystem.dto.TransferRequest;
import com.bankingsystem.banksystem.entity.Account;
import com.bankingsystem.banksystem.entity.Customer;
import com.bankingsystem.banksystem.entity.Transaction;
import com.bankingsystem.banksystem.repository.AccountRepository;
import com.bankingsystem.banksystem.repository.TransactionRepository;
import com.bankingsystem.banksystem.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransferRollbackTest {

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
        senderCustomer = new Customer("Alice Smith", "alice@example.com", "hash", "111", Customer.OnboardingStatus.APPROVED, Customer.Role.CUSTOMER);
        senderCustomer.setCustomerId(1L);

        recipientCustomer = new Customer("Bob Jones", "bob@example.com", "hash", "222", Customer.OnboardingStatus.APPROVED, Customer.Role.CUSTOMER);
        recipientCustomer.setCustomerId(2L);

        senderAccount = new Account(senderCustomer, "100000000001", Account.AccountType.SAVINGS, new BigDecimal("500.00"), Account.AccountStatus.ACTIVE);
        senderAccount.setAccountId(10L);

        recipientAccount = new Account(recipientCustomer, "100000000002", Account.AccountType.SAVINGS, new BigDecimal("100.00"), Account.AccountStatus.ACTIVE);
        recipientAccount.setAccountId(20L);

        senderPrincipal = new UserPrincipal(1L, "alice@example.com", "hash", Customer.Role.CUSTOMER, Customer.OnboardingStatus.APPROVED);
    }

    @Test
    @DisplayName("Exception during transaction persistence propagates to trigger Spring @Transactional rollback")
    void transfer_PersistenceFailure_PropagatesExceptionForRollback() {
        TransferRequest request = new TransferRequest("100000000002", new BigDecimal("100.00"), "Rollback test");

        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of(senderAccount));
        when(accountRepository.findByAccountNumber("100000000002")).thenReturn(Optional.of(recipientAccount));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(senderAccount));
        when(accountRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(recipientAccount));

        // Simulate database constraint or persistence failure when saving the ledger transaction
        when(transactionRepository.save(any(Transaction.class)))
                .thenThrow(new DataIntegrityViolationException("Database constraint failure"));

        assertThatThrownBy(() -> transferService.transfer(request, senderPrincipal))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("Database constraint failure");
    }
}
