package com.bankingsystem.banksystem.service;

import com.bankingsystem.banksystem.dto.TransactionResponse;
import com.bankingsystem.banksystem.entity.Account;
import com.bankingsystem.banksystem.entity.Customer;
import com.bankingsystem.banksystem.entity.Transaction;
import com.bankingsystem.banksystem.exception.TransactionNotFoundException;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private AccountRepository accountRepository;

    @InjectMocks
    private TransactionService transactionService;

    private Customer customer1;
    private Customer customer2;
    private Customer customer3;
    private Account account1;
    private Account account2;
    private Account account3;
    private UserPrincipal customer1Principal;
    private UserPrincipal adminPrincipal;

    @BeforeEach
    void setUp() {
        customer1 = new Customer("Alice Smith", "alice@example.com", "hash", "111", Customer.OnboardingStatus.APPROVED, Customer.Role.CUSTOMER);
        customer1.setCustomerId(1L);

        customer2 = new Customer("Bob Jones", "bob@example.com", "hash", "222", Customer.OnboardingStatus.APPROVED, Customer.Role.CUSTOMER);
        customer2.setCustomerId(2L);

        customer3 = new Customer("Charlie Brown", "charlie@example.com", "hash", "333", Customer.OnboardingStatus.APPROVED, Customer.Role.CUSTOMER);
        customer3.setCustomerId(3L);

        account1 = new Account(customer1, "100000000001", Account.AccountType.SAVINGS, new BigDecimal("500.00"), Account.AccountStatus.ACTIVE);
        account1.setAccountId(10L);

        account2 = new Account(customer2, "100000000002", Account.AccountType.SAVINGS, new BigDecimal("300.00"), Account.AccountStatus.ACTIVE);
        account2.setAccountId(20L);

        account3 = new Account(customer3, "100000000003", Account.AccountType.SAVINGS, new BigDecimal("200.00"), Account.AccountStatus.ACTIVE);
        account3.setAccountId(30L);

        customer1Principal = new UserPrincipal(1L, "alice@example.com", "hash", Customer.Role.CUSTOMER, Customer.OnboardingStatus.APPROVED);
        adminPrincipal = new UserPrincipal(99L, "admin@bank.com", "hash", Customer.Role.ADMIN, Customer.OnboardingStatus.APPROVED);
    }

    @Test
    @DisplayName("Transaction history derives INCOMING and OUTGOING directions relative to customer")
    void getTransactionHistory_DerivesDirectionCorrectly() {
        Transaction outgoingTx = new Transaction("TXN-OUT", account1, account2, new BigDecimal("50.00"), Transaction.TransactionStatus.SUCCESS, "To Bob");
        outgoingTx.setTransactionId(101L);
        outgoingTx.setCreatedAt(Instant.now());

        Transaction incomingTx = new Transaction("TXN-IN", account2, account1, new BigDecimal("75.00"), Transaction.TransactionStatus.SUCCESS, "From Bob");
        incomingTx.setTransactionId(102L);
        incomingTx.setCreatedAt(Instant.now());

        when(accountRepository.findByCustomerCustomerId(1L)).thenReturn(List.of(account1));
        when(transactionRepository.findByAccountIds(eq(List.of(10L)), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(outgoingTx, incomingTx)));

        Page<TransactionResponse> page = transactionService.getTransactionHistory(customer1Principal, null, 0, 20);

        assertThat(page.getContent()).hasSize(2);

        TransactionResponse resp1 = page.getContent().get(0);
        assertThat(resp1.getDirection()).isEqualTo(TransactionResponse.Direction.OUTGOING);
        assertThat(resp1.getCounterpartyAccountNumber()).isEqualTo("100000000002");
        assertThat(resp1.getAmount()).isEqualByComparingTo("50.00");

        TransactionResponse resp2 = page.getContent().get(1);
        assertThat(resp2.getDirection()).isEqualTo(TransactionResponse.Direction.INCOMING);
        assertThat(resp2.getCounterpartyAccountNumber()).isEqualTo("100000000002");
        assertThat(resp2.getAmount()).isEqualByComparingTo("75.00");
    }

    @Test
    @DisplayName("Customer cannot filter history by an account they do not own")
    void getTransactionHistory_OtherCustomerAccount_ThrowsAccessDenied() {
        when(accountRepository.findByAccountNumber("100000000002")).thenReturn(Optional.of(account2));

        assertThatThrownBy(() -> transactionService.getTransactionHistory(customer1Principal, "100000000002", 0, 20))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Access denied: you do not own the account");
    }

    @Test
    @DisplayName("Customer can retrieve transaction details if they were sender or receiver")
    void getTransactionDetails_ParticipantCustomer_Success() {
        Transaction tx = new Transaction("TXN-1234", account1, account2, new BigDecimal("50.00"), Transaction.TransactionStatus.SUCCESS, "Dinner");
        tx.setTransactionId(101L);
        tx.setCreatedAt(Instant.now());

        when(transactionRepository.findById(101L)).thenReturn(Optional.of(tx));

        TransactionResponse response = transactionService.getTransactionDetails("101", customer1Principal);

        assertThat(response).isNotNull();
        assertThat(response.getTransactionReference()).isEqualTo("TXN-1234");
        assertThat(response.getDirection()).isEqualTo(TransactionResponse.Direction.OUTGOING);
        assertThat(response.getCounterpartyAccountNumber()).isEqualTo("100000000002");
    }

    @Test
    @DisplayName("Customer cannot view details of transactions between other customers")
    void getTransactionDetails_NonParticipantCustomer_ThrowsAccessDenied() {
        // Transaction between customer 2 and customer 3
        Transaction tx = new Transaction("TXN-9999", account2, account3, new BigDecimal("40.00"), Transaction.TransactionStatus.SUCCESS, "Private transfer");
        tx.setTransactionId(202L);

        when(transactionRepository.findById(202L)).thenReturn(Optional.of(tx));

        assertThatThrownBy(() -> transactionService.getTransactionDetails("202", customer1Principal))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Access denied: you do not have permission");
    }

    @Test
    @DisplayName("Admin can view any customer's transaction details")
    void getTransactionDetails_Admin_Success() {
        Transaction tx = new Transaction("TXN-9999", account2, account3, new BigDecimal("40.00"), Transaction.TransactionStatus.SUCCESS, "Audit review");
        tx.setTransactionId(202L);

        when(transactionRepository.findById(202L)).thenReturn(Optional.of(tx));

        TransactionResponse response = transactionService.getTransactionDetails("202", adminPrincipal);

        assertThat(response).isNotNull();
        assertThat(response.getTransactionId()).isEqualTo(202L);
    }

    @Test
    @DisplayName("TransactionNotFoundException thrown for missing transaction")
    void getTransactionDetails_NotFound_ThrowsException() {
        when(transactionRepository.findById(999L)).thenReturn(Optional.empty());
        when(transactionRepository.findByTransactionReference("999")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> transactionService.getTransactionDetails("999", customer1Principal))
                .isInstanceOf(TransactionNotFoundException.class)
                .hasMessageContaining("Transaction not found");
    }
}
