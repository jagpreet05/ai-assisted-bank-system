package com.bankingsystem.banksystem.service.assistant;

import com.bankingsystem.banksystem.dto.ActivityAlertResponse;
import com.bankingsystem.banksystem.dto.SpendingSummaryResponse;
import com.bankingsystem.banksystem.entity.Account;
import com.bankingsystem.banksystem.repository.AccountRepository;
import com.bankingsystem.banksystem.security.UserPrincipal;
import com.bankingsystem.banksystem.service.TransactionAnalyzerService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

/**
 * Service that builds safe, strictly read-only customer context for the AI Banking Assistant.
 *
 * <p>Security & Privacy Guarantees:
 * <ul>
 *   <li>Only retrieves records belonging to the authenticated {@link UserPrincipal}.</li>
 *   <li>Never exposes other customers' accounts, balances, or transaction details.</li>
 *   <li>Never exposes credentials, password hashes, or API secrets.</li>
 *   <li>Provides only high-level summary information needed to answer the user's query.</li>
 * </ul>
 */
@Service
public class AssistantContextService {

    private final AccountRepository accountRepository;
    private final TransactionAnalyzerService transactionAnalyzerService;

    public AssistantContextService(AccountRepository accountRepository,
                                  TransactionAnalyzerService transactionAnalyzerService) {
        this.accountRepository = accountRepository;
        this.transactionAnalyzerService = transactionAnalyzerService;
    }

    /**
     * Determines whether the user query is asking about their own personal accounts, balances, or spending.
     */
    public boolean queryRequiresCustomerContext(String userMessage) {
        if (userMessage == null || userMessage.isBlank()) {
            return false;
        }
        String lower = userMessage.toLowerCase(Locale.ROOT);
        return lower.contains("balance")
                || lower.contains("account")
                || lower.contains("spend")
                || lower.contains("spent")
                || lower.contains("category")
                || lower.contains("alert")
                || lower.contains("summary")
                || lower.contains("how much")
                || lower.contains("my money")
                || lower.contains("transactions");
    }

    /**
     * Builds safe, scoped read-only customer context for the authenticated customer.
     *
     * @param principal authenticated user principal
     * @param userMessage user's question
     * @return sanitized string of customer context, or empty string if not applicable
     */
    public String buildSafeContext(UserPrincipal principal, String userMessage) {
        if (principal == null || !queryRequiresCustomerContext(userMessage)) {
            return "";
        }

        Long customerId = principal.getCustomerId();
        List<Account> accounts = accountRepository.findByCustomerCustomerId(customerId);

        if (accounts.isEmpty()) {
            return "Authenticated customer has 0 active bank accounts.";
        }

        StringBuilder context = new StringBuilder();
        context.append("Authenticated Customer Accounts:\n");
        for (Account acc : accounts) {
            context.append("- Account ").append(acc.getAccountNumber())
                   .append(" (").append(acc.getAccountType()).append("): ")
                   .append("Status ").append(acc.getStatus()).append(", ")
                   .append("Balance: ₹").append(acc.getBalance()).append("\n");
        }

        String lower = userMessage.toLowerCase(Locale.ROOT);

        // Include spending summary if asked
        if (lower.contains("spend") || lower.contains("spent") || lower.contains("category") || lower.contains("summary")) {
            try {
                SpendingSummaryResponse summary = transactionAnalyzerService.getSpendingSummary(principal, null, null);
                context.append("\nRecent Spending Summary:\n")
                       .append("- Total Incoming: ₹").append(summary.getTotalIncoming()).append("\n")
                       .append("- Total Outgoing Spending: ₹").append(summary.getTotalOutgoing()).append("\n")
                       .append("- Total Transactions Analyzed: ").append(summary.getTransactionCount()).append("\n");
                if (summary.getCategoryTotals() != null && !summary.getCategoryTotals().isEmpty()) {
                    context.append("- Spending by Category: ").append(summary.getCategoryTotals()).append("\n");
                }
            } catch (Exception ignored) {
                // If analyzer fails or returns empty, do not break context building
            }
        }

        // Include alerts if asked
        if (lower.contains("alert") || lower.contains("unusual") || lower.contains("warning") || lower.contains("flag")) {
            try {
                List<ActivityAlertResponse> alerts = transactionAnalyzerService.getActivityAlerts(principal);
                if (alerts.isEmpty()) {
                    context.append("\nUnusual Activity Alerts: None. No suspicious transactions detected.\n");
                } else {
                    context.append("\nUnusual Activity Alerts:\n");
                    for (ActivityAlertResponse alert : alerts) {
                        context.append("- [").append(alert.getRule()).append("] ")
                               .append(alert.getReason()).append("\n");
                    }
                }
            } catch (Exception ignored) {
                // Fallback safely
            }
        }

        return context.toString();
    }
}
