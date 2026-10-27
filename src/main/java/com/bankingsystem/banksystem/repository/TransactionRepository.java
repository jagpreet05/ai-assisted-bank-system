package com.bankingsystem.banksystem.repository;

import com.bankingsystem.banksystem.entity.Transaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for {@link Transaction} ledger entities.
 */
@Repository
public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    /**
     * Finds a transaction by its unique reference string.
     *
     * @param transactionReference unique reference
     * @return Optional containing the transaction if found
     */
    Optional<Transaction> findByTransactionReference(String transactionReference);

    /**
     * Checks if a transaction exists with the given reference string.
     */
    boolean existsByTransactionReference(String transactionReference);

    /**
     * Checks if an account has already received a specific transaction type (e.g. WELCOME_BONUS).
     */
    boolean existsByDestinationAccountAccountIdAndTransactionType(Long destinationAccountId, Transaction.TransactionType transactionType);

    /**
     * Finds all transactions where any of the given account IDs was the source or destination,
     * ordered by creation timestamp descending.
     *
     * @param accountIds list of account IDs
     * @return list of transactions
     */
    @Query("SELECT t FROM Transaction t LEFT JOIN t.sourceAccount s WHERE s.accountId IN :accountIds OR t.destinationAccount.accountId IN :accountIds ORDER BY t.createdAt DESC")
    List<Transaction> findByAccountIdsOrderByCreatedAtDesc(@Param("accountIds") List<Long> accountIds);

    /**
     * Finds paginated transactions where any of the given account IDs was the source or destination.
     *
     * @param accountIds list of account IDs
     * @param pageable pagination parameters
     * @return Page of transactions
     */
    @Query("SELECT t FROM Transaction t LEFT JOIN t.sourceAccount s WHERE s.accountId IN :accountIds OR t.destinationAccount.accountId IN :accountIds ORDER BY t.createdAt DESC")
    Page<Transaction> findByAccountIds(@Param("accountIds") List<Long> accountIds, Pageable pageable);

    /**
     * Finds all transactions for a single account (source or destination).
     *
     * @param accountId account ID
     * @param pageable pagination parameters
     * @return Page of transactions
     */
    @Query("SELECT t FROM Transaction t LEFT JOIN t.sourceAccount s WHERE s.accountId = :accountId OR t.destinationAccount.accountId = :accountId ORDER BY t.createdAt DESC")
    Page<Transaction> findByAccountId(@Param("accountId") Long accountId, Pageable pageable);

    /**
     * Finds paginated transactions involving any of the given account IDs within an optional date range.
     *
     * @param accountIds  list of account IDs belonging to the customer
     * @param start       inclusive lower bound (null means no lower bound)
     * @param end         inclusive upper bound (null means no upper bound)
     * @param pageable    pagination parameters
     * @return Page of transactions
     */
    @Query("SELECT t FROM Transaction t LEFT JOIN t.sourceAccount s " +
           "WHERE (s.accountId IN :accountIds OR t.destinationAccount.accountId IN :accountIds) " +
           "AND (:start IS NULL OR t.createdAt >= :start) " +
           "AND (:end IS NULL OR t.createdAt <= :end) " +
           "ORDER BY t.createdAt DESC")
    Page<Transaction> findByAccountIdsAndDateRange(
            @Param("accountIds") List<Long> accountIds,
            @Param("start") Instant start,
            @Param("end") Instant end,
            Pageable pageable);

    /**
     * Finds all outgoing (source) TRANSFER transactions for the given account IDs, most recent first.
     * Used exclusively by the unusual-activity detector — does NOT include DEPOSIT or WELCOME_BONUS.
     *
     * @param accountIds list of account IDs belonging to the customer
     * @return list of outgoing transfer transactions ordered by createdAt descending
     */
    @Query("SELECT t FROM Transaction t " +
           "WHERE t.sourceAccount.accountId IN :accountIds " +
           "AND t.transactionType = com.bankingsystem.banksystem.entity.Transaction.TransactionType.TRANSFER " +
           "ORDER BY t.createdAt DESC")
    List<Transaction> findOutgoingTransfersByAccountIds(@Param("accountIds") List<Long> accountIds);
}
