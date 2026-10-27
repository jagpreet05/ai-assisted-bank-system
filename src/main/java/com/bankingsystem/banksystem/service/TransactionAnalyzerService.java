package com.bankingsystem.banksystem.service;

import com.bankingsystem.banksystem.analyzer.ActivityAlert;
import com.bankingsystem.banksystem.analyzer.TransactionCategorizer;
import com.bankingsystem.banksystem.analyzer.TransactionCategory;
import com.bankingsystem.banksystem.analyzer.UnusualActivityDetector;
import com.bankingsystem.banksystem.dto.ActivityAlertResponse;
import com.bankingsystem.banksystem.dto.CategorizedTransactionResponse;
import com.bankingsystem.banksystem.dto.SpendingSummaryResponse;
import com.bankingsystem.banksystem.entity.Account;
import com.bankingsystem.banksystem.entity.Customer;
import com.bankingsystem.banksystem.entity.Transaction;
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

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service powering the Smart Transaction Analyzer (Milestone 4).
 *
 * <h2>Read-only Contract</h2>
 * <p>This service never writes to or modifies any ledger record, account balance, or customer data.
 * All analysis is derived from the existing {@code transactions} table via read-only queries.
 *
 * <h2>Ownership Enforcement</h2>
 * <p>All methods derive the customer identity exclusively from the {@link UserPrincipal} JWT principal.
 * Customers may only view their own transactions. ADMIN users use the same endpoints but are
 * restricted to their own data via the same principal-based lookup (admin-specific bulk views
 * are not exposed to prevent leaking all customers' financial data).
 *
 * <h2>Accounting Semantics</h2>
 * <ul>
 *   <li><b>Outgoing</b>: transactions where the customer's account is the {@code sourceAccount}.
 *       Only TRANSFER-type qualify; DEPOSIT and WELCOME_BONUS have no source account.</li>
 *   <li><b>Incoming</b>: transactions where the customer's account is the {@code destinationAccount},
 *       regardless of type. This includes transfers from others, admin deposits, and welcome bonuses.</li>
 *   <li><b>categoryTotals</b>: outgoing spend grouped by category, plus an INCOME bucket for all incoming.</li>
 *   <li><b>monthlyTotals</b>: outgoing spend grouped by UTC calendar month (YYYY-MM).</li>
 * </ul>
 *
 * <h2>Date Boundaries</h2>
 * <p>Date parameters are interpreted in UTC. A {@code startDate} of {@code 2024-01-01} becomes
 * {@code 2024-01-01T00:00:00Z} (inclusive). An {@code endDate} of {@code 2024-01-31} becomes
 * {@code 2024-01-31T23:59:59.999999999Z} (inclusive). Omitting a date means no bound on that side.
 */
@Service
public class TransactionAnalyzerService {

    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final TransactionCategorizer categorizer;
    private final UnusualActivityDetector detector;

    public TransactionAnalyzerService(TransactionRepository transactionRepository,
                                      AccountRepository accountRepository,
                                      TransactionCategorizer categorizer,
                                      UnusualActivityDetector detector) {
        this.transactionRepository = transactionRepository;
        this.accountRepository = accountRepository;
        this.categorizer = categorizer;
        this.detector = detector;
    }

    // =========================================================================
    // Feature 2 — Spending Summary
    // =========================================================================

    /**
     * Returns a spending summary for the authenticated customer over an optional date range.
     *
     * @param principal authenticated user principal (identity from JWT)
     * @param startDate optional inclusive start date (ISO-8601 local date, interpreted as UTC midnight)
     * @param endDate   optional inclusive end date (ISO-8601 local date, interpreted as end of UTC day)
     * @return populated {@link SpendingSummaryResponse}
     */
    @Transactional(readOnly = true)
    public SpendingSummaryResponse getSpendingSummary(UserPrincipal principal,
                                                      LocalDate startDate,
                                                      LocalDate endDate) {
        requireAuthenticated(principal);
        validateDateRange(startDate, endDate);

        List<Long> accountIds = getCustomerAccountIds(principal.getCustomerId());
        if (accountIds.isEmpty()) {
            return emptySpendingSummary(startDate, endDate);
        }

        Instant start = startDate != null ? startDate.atStartOfDay().toInstant(ZoneOffset.UTC) : null;
        Instant end   = endDate   != null ? endDate.atTime(23, 59, 59, 999_999_999).toInstant(ZoneOffset.UTC) : null;

        // Fetch all pages (no pagination; analysis requires the full result set)
        Pageable all = PageRequest.of(0, Integer.MAX_VALUE, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Transaction> page = transactionRepository.findByAccountIdsAndDateRange(accountIds, start, end, all);
        List<Transaction> transactions = page.getContent();

        BigDecimal totalIncoming = BigDecimal.ZERO;
        BigDecimal totalOutgoing = BigDecimal.ZERO;
        Map<TransactionCategory, BigDecimal> categoryTotals = new EnumMap<>(TransactionCategory.class);
        Map<YearMonth, BigDecimal> monthlyOutgoing = new TreeMap<>();

        Long customerId = principal.getCustomerId();
        Set<Long> accountIdSet = new HashSet<>(accountIds);

        for (Transaction tx : transactions) {
            if (tx.getAmount() == null || tx.getStatus() != Transaction.TransactionStatus.SUCCESS) {
                continue;
            }

            BigDecimal amount = tx.getAmount().setScale(2, RoundingMode.HALF_UP);
            boolean isOutgoing = isOutgoing(tx, accountIdSet);
            boolean isIncoming = isIncoming(tx, accountIdSet);
            TransactionCategory category = categorizer.categorize(tx);

            if (isOutgoing) {
                totalOutgoing = totalOutgoing.add(amount);
                // Category spending total for outgoing
                categoryTotals.merge(category, amount, BigDecimal::add);
                // Monthly outgoing
                if (tx.getCreatedAt() != null) {
                    YearMonth ym = YearMonth.from(tx.getCreatedAt().atZone(ZoneOffset.UTC));
                    monthlyOutgoing.merge(ym, amount, BigDecimal::add);
                }
            }
            if (isIncoming) {
                totalIncoming = totalIncoming.add(amount);
                // Incoming funds go into the INCOME category bucket
                categoryTotals.merge(TransactionCategory.INCOME, amount, BigDecimal::add);
            }
        }

        return new SpendingSummaryResponse(
                totalIncoming.setScale(2, RoundingMode.HALF_UP),
                totalOutgoing.setScale(2, RoundingMode.HALF_UP),
                transactions.size(),
                categoryTotals,
                monthlyOutgoing,
                startDate != null ? startDate.toString() : null,
                endDate   != null ? endDate.toString()   : null
        );
    }

    // =========================================================================
    // Feature 3 — Categorized Transaction Analysis
    // =========================================================================

    /**
     * Returns a paginated list of categorized transactions for the authenticated customer,
     * optionally filtered by date range and category.
     *
     * @param principal authenticated user principal
     * @param startDate optional inclusive start date (UTC)
     * @param endDate   optional inclusive end date (UTC)
     * @param category  optional category filter
     * @param page      zero-based page index
     * @param size      page size (clamped to 1–100)
     * @return Page of {@link CategorizedTransactionResponse}
     */
    @Transactional(readOnly = true)
    public Page<CategorizedTransactionResponse> getCategorizedTransactions(UserPrincipal principal,
                                                                           LocalDate startDate,
                                                                           LocalDate endDate,
                                                                           TransactionCategory category,
                                                                           int page,
                                                                           int size) {
        requireAuthenticated(principal);
        validateDateRange(startDate, endDate);

        List<Long> accountIds = getCustomerAccountIds(principal.getCustomerId());
        if (accountIds.isEmpty()) {
            return Page.empty();
        }

        int effectivePage = Math.max(0, page);
        int effectiveSize = Math.min(Math.max(1, size), 100);

        Instant start = startDate != null ? startDate.atStartOfDay().toInstant(ZoneOffset.UTC) : null;
        Instant end   = endDate   != null ? endDate.atTime(23, 59, 59, 999_999_999).toInstant(ZoneOffset.UTC) : null;

        Long customerId = principal.getCustomerId();

        if (category != null) {
            // Category filter: fetch all within date range and apply in-memory category filter,
            // then manually page. This avoids JPA complexity for small result sets.
            Pageable all = PageRequest.of(0, Integer.MAX_VALUE, Sort.by(Sort.Direction.DESC, "createdAt"));
            List<Transaction> all_txs = transactionRepository
                    .findByAccountIdsAndDateRange(accountIds, start, end, all)
                    .getContent();

            List<CategorizedTransactionResponse> filtered = all_txs.stream()
                    .filter(tx -> categorizer.categorize(tx) == category)
                    .map(tx -> CategorizedTransactionResponse.fromEntity(tx, customerId, categorizer.categorize(tx)))
                    .collect(Collectors.toList());

            // Manual pagination
            int fromIdx = effectivePage * effectiveSize;
            if (fromIdx >= filtered.size()) {
                return Page.empty(PageRequest.of(effectivePage, effectiveSize));
            }
            int toIdx = Math.min(fromIdx + effectiveSize, filtered.size());
            List<CategorizedTransactionResponse> pageContent = filtered.subList(fromIdx, toIdx);
            return new org.springframework.data.domain.PageImpl<>(
                    pageContent,
                    PageRequest.of(effectivePage, effectiveSize),
                    filtered.size()
            );
        }

        // No category filter — let database handle pagination
        Pageable pageable = PageRequest.of(effectivePage, effectiveSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        return transactionRepository.findByAccountIdsAndDateRange(accountIds, start, end, pageable)
                .map(tx -> CategorizedTransactionResponse.fromEntity(tx, customerId, categorizer.categorize(tx)));
    }

    // =========================================================================
    // Feature 4 — Unusual Activity Alerts
    // =========================================================================

    /**
     * Returns unusual-activity review alerts for the authenticated customer.
     *
     * <p>Only outgoing TRANSFER transactions are analysed. Incoming DEPOSITs and WELCOME_BONUSes
     * are never flagged. Results are informational only — no transactions are blocked.
     *
     * @param principal authenticated user principal
     * @return list of {@link ActivityAlertResponse} (may be empty)
     */
    @Transactional(readOnly = true)
    public List<ActivityAlertResponse> getActivityAlerts(UserPrincipal principal) {
        requireAuthenticated(principal);

        List<Long> accountIds = getCustomerAccountIds(principal.getCustomerId());
        if (accountIds.isEmpty()) {
            return List.of();
        }

        List<Transaction> outgoing = transactionRepository.findOutgoingTransfersByAccountIds(accountIds);
        List<ActivityAlert> alerts = detector.detectAlerts(outgoing);

        return alerts.stream()
                .map(a -> new ActivityAlertResponse(
                        a.getRule(),
                        a.getReason(),
                        a.getTransactionReference(),
                        a.getAmount(),
                        a.getDetectedAt()
                ))
                .collect(Collectors.toList());
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private void requireAuthenticated(UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required.");
        }
    }

    private void validateDateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new IllegalArgumentException(
                    "startDate (" + startDate + ") must not be after endDate (" + endDate + ").");
        }
    }

    /**
     * Returns account IDs owned by the given customer. Ownership is always derived from
     * the customer's JWT principal — callers cannot supply an arbitrary customer ID.
     */
    private List<Long> getCustomerAccountIds(Long customerId) {
        return accountRepository.findByCustomerCustomerId(customerId)
                .stream()
                .map(Account::getAccountId)
                .collect(Collectors.toList());
    }

    /**
     * Returns true if the transaction is outgoing for the customer (source account belongs to them).
     */
    private boolean isOutgoing(Transaction tx, Set<Long> accountIdSet) {
        return tx.getSourceAccount() != null
                && tx.getSourceAccount().getAccountId() != null
                && accountIdSet.contains(tx.getSourceAccount().getAccountId());
    }

    /**
     * Returns true if the transaction is incoming for the customer (destination account belongs to them).
     */
    private boolean isIncoming(Transaction tx, Set<Long> accountIdSet) {
        return tx.getDestinationAccount() != null
                && tx.getDestinationAccount().getAccountId() != null
                && accountIdSet.contains(tx.getDestinationAccount().getAccountId());
    }

    private SpendingSummaryResponse emptySpendingSummary(LocalDate startDate, LocalDate endDate) {
        return new SpendingSummaryResponse(
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                0L,
                Collections.emptyMap(),
                Collections.emptyMap(),
                startDate != null ? startDate.toString() : null,
                endDate   != null ? endDate.toString()   : null
        );
    }
}
