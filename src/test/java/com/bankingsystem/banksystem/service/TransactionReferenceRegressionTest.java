package com.bankingsystem.banksystem.service;

import com.bankingsystem.banksystem.dto.AccountCreateRequest;
import com.bankingsystem.banksystem.dto.AccountResponse;
import com.bankingsystem.banksystem.dto.DepositRequest;
import com.bankingsystem.banksystem.dto.DepositResponse;
import com.bankingsystem.banksystem.dto.TransferRequest;
import com.bankingsystem.banksystem.dto.TransferResponse;
import com.bankingsystem.banksystem.entity.Account;
import com.bankingsystem.banksystem.entity.Customer;
import com.bankingsystem.banksystem.entity.Transaction;
import com.bankingsystem.banksystem.repository.AccountRepository;
import com.bankingsystem.banksystem.repository.TransactionRepository;
import com.bankingsystem.banksystem.security.UserPrincipal;
import jakarta.persistence.Column;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransactionReferenceRegressionTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private CustomerService customerService;

    @Mock
    private TransactionRepository transactionRepository;

    private AccountService accountService;
    private TransferService transferService;

    private Customer approvedCustomer;
    private Customer recipientCustomer;
    private Account account1;
    private Account account2;
    private UserPrincipal customerPrincipal;
    private UserPrincipal adminPrincipal;

    @BeforeEach
    void setUp() {
        accountService = new AccountService(accountRepository, customerService, transactionRepository);
        transferService = new TransferService(accountRepository, transactionRepository);

        approvedCustomer = new Customer("Diana Prince", "diana@example.com", "hash", null, Customer.OnboardingStatus.APPROVED, Customer.Role.CUSTOMER);
        approvedCustomer.setCustomerId(1L);

        recipientCustomer = new Customer("Bruce Wayne", "bruce@example.com", "hash", null, Customer.OnboardingStatus.APPROVED, Customer.Role.CUSTOMER);
        recipientCustomer.setCustomerId(2L);

        account1 = new Account(approvedCustomer, "109089141190", Account.AccountType.SAVINGS, new BigDecimal("1000.00"), Account.AccountStatus.ACTIVE);
        account1.setAccountId(10L);

        account2 = new Account(recipientCustomer, "108668207872", Account.AccountType.SAVINGS, new BigDecimal("500.00"), Account.AccountStatus.ACTIVE);
        account2.setAccountId(20L);

        customerPrincipal = new UserPrincipal(1L, "diana@example.com", "hash", Customer.Role.CUSTOMER, Customer.OnboardingStatus.APPROVED);
        adminPrincipal = new UserPrincipal(99L, "admin@bank.com", "hash", Customer.Role.ADMIN, Customer.OnboardingStatus.APPROVED);
    }

    @Test
    @DisplayName("Transaction entity mapping specifies length = 64 for transaction_reference")
    void transactionEntity_ColumnMappingHasLength64() throws NoSuchFieldException {
        Field field = Transaction.class.getDeclaredField("transactionReference");
        Column column = field.getAnnotation(Column.class);

        assertThat(column).isNotNull();
        assertThat(column.name()).isEqualTo("transaction_reference");
        assertThat(column.length()).isEqualTo(64);
        assertThat(column.nullable()).isFalse();
        assertThat(column.unique()).isTrue();
    }

    @Test
    @DisplayName("Deposit reference format (DEP-UUID) is 40 characters and fits within VARCHAR(64)")
    void depositReference_Exceeds36CharsAndFitsWithin64() {
        when(accountRepository.findByAccountNumber("109089141190")).thenReturn(Optional.of(account1));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(account1));

        DepositRequest request = new DepositRequest(new BigDecimal("1000.00"), "Initial demo deposit");
        DepositResponse response = accountService.deposit("109089141190", request, adminPrincipal);

        assertThat(response).isNotNull();
        String ref = response.getTransactionReference();

        // 4 chars prefix ('DEP-') + 36 chars UUID = 40 chars
        assertThat(ref).startsWith("DEP-");
        assertThat(ref.length()).isEqualTo(40);
        assertThat(ref.length()).isGreaterThan(36); // would truncate on old VARCHAR(36)
        assertThat(ref.length()).isLessThanOrEqualTo(64); // fits comfortably in VARCHAR(64)

        ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository).save(captor.capture());
        Transaction savedTx = captor.getValue();
        assertThat(savedTx.getTransactionReference()).isEqualTo(ref);
        assertThat(savedTx.getTransactionReference().length()).isEqualTo(40);
    }

    @Test
    @DisplayName("Transfer reference format (TXN-UUID) is 40 characters and fits within VARCHAR(64)")
    void transferReference_Exceeds36CharsAndFitsWithin64() {
        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of(account1));
        when(accountRepository.findByAccountNumber("108668207872")).thenReturn(Optional.of(account2));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(account1));
        when(accountRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(account2));

        when(transactionRepository.save(any(Transaction.class))).thenAnswer(i -> {
            Transaction tx = i.getArgument(0);
            tx.setTransactionId(101L);
            return tx;
        });

        TransferRequest request = new TransferRequest("108668207872", new BigDecimal("100.00"), "Transfer test");
        TransferResponse response = transferService.transfer(request, customerPrincipal);

        assertThat(response).isNotNull();
        String ref = response.getTransactionReference();

        // 4 chars prefix ('TXN-') + 36 chars UUID = 40 chars
        assertThat(ref).startsWith("TXN-");
        assertThat(ref.length()).isEqualTo(40);
        assertThat(ref.length()).isGreaterThan(36); // would truncate on old VARCHAR(36)
        assertThat(ref.length()).isLessThanOrEqualTo(64); // fits comfortably in VARCHAR(64)
    }

    @Test
    @DisplayName("Welcome bonus reference format (WB-accountNumber) is deterministic, 15 characters, and fits within VARCHAR(64)")
    void welcomeBonusReference_IsDeterministicAndFitsWithin64() {
        when(customerService.getCustomerEntity(1L)).thenReturn(approvedCustomer);
        when(accountRepository.existsByAccountNumber(anyString())).thenReturn(false);
        when(accountRepository.save(any(Account.class))).thenAnswer(i -> {
            Account acc = i.getArgument(0);
            acc.setAccountId(11L);
            acc.setCreatedAt(Instant.now());
            acc.setUpdatedAt(Instant.now());
            return acc;
        });

        AccountCreateRequest request = new AccountCreateRequest(1L, Account.AccountType.SAVINGS);
        AccountResponse response = accountService.createAccount(request, customerPrincipal);

        String expectedRef = "WB-" + response.getAccountNumber();
        assertThat(expectedRef).startsWith("WB-10");
        assertThat(expectedRef.length()).isEqualTo(15);
        assertThat(expectedRef.length()).isLessThanOrEqualTo(64);

        ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository).save(captor.capture());
        Transaction savedTx = captor.getValue();
        assertThat(savedTx.getTransactionReference()).isEqualTo(expectedRef);
    }

    @Test
    @DisplayName("Multiple deposits generate unique references without collision")
    void depositReferences_AreUnique() {
        when(accountRepository.findByAccountNumber("109089141190")).thenReturn(Optional.of(account1));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(account1));

        Set<String> generatedReferences = new HashSet<>();
        for (int i = 0; i < 50; i++) {
            DepositRequest request = new DepositRequest(new BigDecimal("10.00"), "Deposit " + i);
            DepositResponse response = accountService.deposit("109089141190", request, adminPrincipal);
            boolean isNew = generatedReferences.add(response.getTransactionReference());
            assertThat(isNew).isTrue();
        }
        assertThat(generatedReferences).hasSize(50);
    }

    @Test
    @DisplayName("Duplicate reference insertion is rejected by unique constraint")
    void duplicateReference_ThrowsDataIntegrityViolationException() {
        when(accountRepository.findByAccountNumber("109089141190")).thenReturn(Optional.of(account1));
        when(accountRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(account1));

        when(transactionRepository.save(any(Transaction.class)))
                .thenThrow(new DataIntegrityViolationException("Duplicate entry 'DEP-duplicate' for key 'transactions.uq_transactions_reference'"));

        DepositRequest request = new DepositRequest(new BigDecimal("500.00"), "Duplicate test");

        assertThatThrownBy(() -> accountService.deposit("109089141190", request, adminPrincipal))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("Duplicate entry");
    }
}
