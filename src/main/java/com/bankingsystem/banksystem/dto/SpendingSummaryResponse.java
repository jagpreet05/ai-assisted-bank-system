package com.bankingsystem.banksystem.dto;

import com.bankingsystem.banksystem.analyzer.TransactionCategory;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Map;

/**
 * Spending summary for the authenticated customer over an optional date range.
 *
 * <h2>Accounting Semantics</h2>
 * <ul>
 *   <li><b>totalIncoming</b>: sum of amounts where this customer's account is the
 *       <em>destination</em> — includes DEPOSIT, WELCOME_BONUS, and incoming TRANSFER.</li>
 *   <li><b>totalOutgoing</b>: sum of amounts where this customer's account is the
 *       <em>source</em> — only TRANSFER-type transactions qualify (DEPOSITs and
 *       WELCOME_BONUSes have no source account and are never counted as spending).</li>
 *   <li><b>categoryTotals</b>: each category total reflects the <em>outgoing</em> spend
 *       for TRANSFER transactions, plus the INCOME category total for incoming funds.
 *       A single TRANSFER-type transaction increments only one category.</li>
 *   <li><b>monthlyTotals</b>: outgoing spend grouped by calendar month (YYYY-MM).</li>
 * </ul>
 *
 * <p>No amount is double-counted. An internal TRANSFER adds to the sender's
 * {@code totalOutgoing} and to the receiver's {@code totalIncoming} independently.
 */
public class SpendingSummaryResponse {

    private BigDecimal totalIncoming;
    private BigDecimal totalOutgoing;
    private long transactionCount;
    private Map<TransactionCategory, BigDecimal> categoryTotals;
    private Map<YearMonth, BigDecimal> monthlyOutgoingTotals;
    private String startDate;
    private String endDate;

    public SpendingSummaryResponse() {
    }

    public SpendingSummaryResponse(BigDecimal totalIncoming,
                                   BigDecimal totalOutgoing,
                                   long transactionCount,
                                   Map<TransactionCategory, BigDecimal> categoryTotals,
                                   Map<YearMonth, BigDecimal> monthlyOutgoingTotals,
                                   String startDate,
                                   String endDate) {
        this.totalIncoming = totalIncoming;
        this.totalOutgoing = totalOutgoing;
        this.transactionCount = transactionCount;
        this.categoryTotals = categoryTotals;
        this.monthlyOutgoingTotals = monthlyOutgoingTotals;
        this.startDate = startDate;
        this.endDate = endDate;
    }

    // -------------------------------------------------------------------------
    // Getters and Setters
    // -------------------------------------------------------------------------

    public BigDecimal getTotalIncoming() { return totalIncoming; }
    public void setTotalIncoming(BigDecimal totalIncoming) { this.totalIncoming = totalIncoming; }

    public BigDecimal getTotalOutgoing() { return totalOutgoing; }
    public void setTotalOutgoing(BigDecimal totalOutgoing) { this.totalOutgoing = totalOutgoing; }

    public long getTransactionCount() { return transactionCount; }
    public void setTransactionCount(long transactionCount) { this.transactionCount = transactionCount; }

    public Map<TransactionCategory, BigDecimal> getCategoryTotals() { return categoryTotals; }
    public void setCategoryTotals(Map<TransactionCategory, BigDecimal> categoryTotals) { this.categoryTotals = categoryTotals; }

    public Map<YearMonth, BigDecimal> getMonthlyOutgoingTotals() { return monthlyOutgoingTotals; }
    public void setMonthlyOutgoingTotals(Map<YearMonth, BigDecimal> monthlyOutgoingTotals) { this.monthlyOutgoingTotals = monthlyOutgoingTotals; }

    public String getStartDate() { return startDate; }
    public void setStartDate(String startDate) { this.startDate = startDate; }

    public String getEndDate() { return endDate; }
    public void setEndDate(String endDate) { this.endDate = endDate; }
}
