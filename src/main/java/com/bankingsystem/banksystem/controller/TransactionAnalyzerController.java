package com.bankingsystem.banksystem.controller;

import com.bankingsystem.banksystem.analyzer.TransactionCategory;
import com.bankingsystem.banksystem.dto.ActivityAlertResponse;
import com.bankingsystem.banksystem.dto.CategorizedTransactionResponse;
import com.bankingsystem.banksystem.dto.SpendingSummaryResponse;
import com.bankingsystem.banksystem.security.UserPrincipal;
import com.bankingsystem.banksystem.service.TransactionAnalyzerService;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * REST controller exposing the Smart Transaction Analyzer endpoints (Milestone 4).
 *
 * <h2>Security Model</h2>
 * <p>All endpoints require a valid JWT bearer token. Customer identity is derived
 * from the {@link UserPrincipal} injected by Spring Security — callers cannot supply
 * a {@code customerId} parameter to access another customer's data.
 *
 * <h2>Endpoints</h2>
 * <ul>
 *   <li>{@code GET /api/analyzer/summary}   — spending summary with optional date range</li>
 *   <li>{@code GET /api/analyzer/transactions} — paginated categorized transactions with filters</li>
 *   <li>{@code GET /api/analyzer/alerts}    — unusual-activity review alerts</li>
 * </ul>
 *
 * <p>All endpoints are open to both CUSTOMER and ADMIN roles but are always scoped to
 * the authenticated principal's own data.
 */
@RestController
@RequestMapping("/api/analyzer")
public class TransactionAnalyzerController {

    private final TransactionAnalyzerService analyzerService;

    public TransactionAnalyzerController(TransactionAnalyzerService analyzerService) {
        this.analyzerService = analyzerService;
    }

    /**
     * Returns a spending summary for the authenticated customer.
     *
     * <p>All amounts use BigDecimal with 2 decimal places. Incoming and outgoing totals
     * are never double-counted. See {@link SpendingSummaryResponse} for accounting semantics.
     *
     * @param principal authenticated user principal (from JWT)
     * @param startDate optional inclusive start date in {@code yyyy-MM-dd} format (UTC midnight)
     * @param endDate   optional inclusive end date in {@code yyyy-MM-dd} format (end of UTC day)
     * @return 200 OK with {@link SpendingSummaryResponse}
     * @throws IllegalArgumentException if startDate is after endDate (handled by GlobalExceptionHandler → 400)
     */
    @GetMapping("/summary")
    public ResponseEntity<SpendingSummaryResponse> getSpendingSummary(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required.");
        }
        return ResponseEntity.ok(analyzerService.getSpendingSummary(principal, startDate, endDate));
    }

    /**
     * Returns a paginated list of the authenticated customer's transactions, each enriched
     * with a rule-based {@link TransactionCategory}.
     *
     * @param principal authenticated user principal (from JWT)
     * @param startDate optional inclusive start date ({@code yyyy-MM-dd})
     * @param endDate   optional inclusive end date ({@code yyyy-MM-dd})
     * @param category  optional category filter (one of FOOD, SHOPPING, TRANSPORT, BILLS, ENTERTAINMENT,
     *                  TRANSFER, INCOME, OTHER)
     * @param page      zero-based page index (default 0)
     * @param size      page size, clamped to 1–100 (default 20)
     * @return 200 OK with Page of {@link CategorizedTransactionResponse}
     */
    @GetMapping("/transactions")
    public ResponseEntity<Page<CategorizedTransactionResponse>> getCategorizedTransactions(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) TransactionCategory category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required.");
        }
        return ResponseEntity.ok(
                analyzerService.getCategorizedTransactions(principal, startDate, endDate, category, page, size));
    }

    /**
     * Returns unusual-activity review alerts for the authenticated customer.
     *
     * <p>Alerts are informational — no transactions are blocked and no balances are changed.
     * Only outgoing transfers are analysed; incoming deposits are never flagged.
     *
     * @param principal authenticated user principal (from JWT)
     * @return 200 OK with list of {@link ActivityAlertResponse} (may be empty)
     */
    @GetMapping("/alerts")
    public ResponseEntity<List<ActivityAlertResponse>> getActivityAlerts(
            @AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required.");
        }
        return ResponseEntity.ok(analyzerService.getActivityAlerts(principal));
    }
}
