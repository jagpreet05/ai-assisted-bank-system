package com.bankingsystem.banksystem.repository;

import com.bankingsystem.banksystem.entity.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for {@link Account} entities.
 */
@Repository
public interface AccountRepository extends JpaRepository<Account, Long> {

    /**
     * Lists all bank accounts belonging to a specific customer.
     *
     * @param customerId ID of the owning customer
     * @return list of accounts
     */
    List<Account> findByCustomerCustomerId(Long customerId);

    /**
     * Finds an account by its unique account number.
     *
     * @param accountNumber unique account number
     * @return an Optional containing the Account if found
     */
    Optional<Account> findByAccountNumber(String accountNumber);

    /**
     * Checks if an account already exists with the given account number.
     *
     * @param accountNumber account number to check
     * @return true if an account exists with this number
     */
    boolean existsByAccountNumber(String accountNumber);

    /**
     * Finds an account by ID with a pessimistic write lock (SELECT ... FOR UPDATE).
     * Used during transfer operations to ensure consistent state and prevent lost updates or race conditions.
     *
     * @param accountId primary key of the account
     * @return an Optional containing the locked Account
     */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("SELECT a FROM Account a WHERE a.accountId = :accountId")
    Optional<Account> findByIdForUpdate(@org.springframework.data.repository.query.Param("accountId") Long accountId);
}
