package com.bankingsystem.banksystem.analyzer;

import com.bankingsystem.banksystem.entity.Transaction;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Deterministic, rule-based transaction categorizer.
 *
 * <h2>Categorization Algorithm</h2>
 * <p>Rules are evaluated in strict priority order. The first matching rule wins.
 * No database records are altered; categorization is a read-only analytical step.
 *
 * <ol>
 *   <li><b>INCOME</b> — TransactionType is {@code DEPOSIT} or {@code WELCOME_BONUS}.</li>
 *   <li><b>TRANSFER</b> — TransactionType is {@code TRANSFER} AND no description keyword overrides it.</li>
 *   <li><b>FOOD</b> — Description contains any food keyword (priority 3).</li>
 *   <li><b>SHOPPING</b> — Description contains any shopping keyword (priority 4).</li>
 *   <li><b>TRANSPORT</b> — Description contains any transport keyword (priority 5).</li>
 *   <li><b>BILLS</b> — Description contains any bills keyword (priority 6).</li>
 *   <li><b>ENTERTAINMENT</b> — Description contains any entertainment keyword (priority 7).</li>
 *   <li><b>OTHER</b> — Safe fallback when nothing else matches.</li>
 * </ol>
 *
 * <p>Keyword matching is case-insensitive. The description check applies only to
 * TRANSFER-type transactions — DEPOSIT and WELCOME_BONUS are always INCOME regardless
 * of their description text, because they represent money flowing into the customer's account.
 */
@Component
public class TransactionCategorizer {

    /** Keywords that indicate food/dining spend in a transfer description. */
    private static final List<String> FOOD_KEYWORDS = List.of(
            "food", "grocery", "groceries", "restaurant", "cafe", "coffee",
            "dining", "lunch", "dinner", "breakfast", "pizza", "burger",
            "snack", "bakery", "canteen", "swiggy", "zomato", "eat"
    );

    /** Keywords that indicate retail shopping spend. */
    private static final List<String> SHOPPING_KEYWORDS = List.of(
            "shopping", "purchase", "bought", "store", "mall", "market",
            "retail", "amazon", "flipkart", "myntra", "cloth", "apparels",
            "shoes", "online order", "e-commerce"
    );

    /** Keywords that indicate transport spend. */
    private static final List<String> TRANSPORT_KEYWORDS = List.of(
            "transport", "taxi", "uber", "ola", "cab", "petrol", "fuel",
            "toll", "metro", "bus", "train", "auto", "parking",
            "flight", "air ticket", "railway"
    );

    /** Keywords that indicate utility bills or subscriptions. */
    private static final List<String> BILLS_KEYWORDS = List.of(
            "bill", "utility", "electric", "electricity", "water", "gas",
            "recharge", "mobile recharge", "subscription", "internet",
            "broadband", "insurance", "emi", "loan", "rent", "maintenance"
    );

    /** Keywords that indicate entertainment spend. */
    private static final List<String> ENTERTAINMENT_KEYWORDS = List.of(
            "entertainment", "movie", "cinema", "game", "gaming",
            "music", "streaming", "netflix", "hotstar", "spotify",
            "sport", "gym", "fitness", "concert", "show", "event"
    );

    /** Ordered map from category to its keyword list — evaluated after type rules. */
    private static final Map<TransactionCategory, List<String>> KEYWORD_RULES =
            // LinkedHashMap order preserved at definition time via Map.of is unspecified;
            // we evaluate these in a hard-coded sequence in categorize() below.
            Map.of(
                    TransactionCategory.FOOD, FOOD_KEYWORDS,
                    TransactionCategory.SHOPPING, SHOPPING_KEYWORDS,
                    TransactionCategory.TRANSPORT, TRANSPORT_KEYWORDS,
                    TransactionCategory.BILLS, BILLS_KEYWORDS,
                    TransactionCategory.ENTERTAINMENT, ENTERTAINMENT_KEYWORDS
            );

    /**
     * Categorizes a single transaction using deterministic rules.
     *
     * @param transaction the ledger transaction to categorize (never modified)
     * @return the inferred {@link TransactionCategory}
     */
    public TransactionCategory categorize(Transaction transaction) {
        if (transaction == null) {
            return TransactionCategory.OTHER;
        }

        Transaction.TransactionType type = transaction.getTransactionType();

        // Rule 1 — INCOME: deposits and welcome bonuses are always incoming funds
        if (type == Transaction.TransactionType.DEPOSIT
                || type == Transaction.TransactionType.WELCOME_BONUS) {
            return TransactionCategory.INCOME;
        }

        // Rule 2 onwards — apply only to TRANSFER-type transactions
        // First check description keywords in priority order
        String desc = transaction.getDescription();
        if (desc != null && !desc.isBlank()) {
            String lower = desc.toLowerCase(Locale.ROOT);

            // Priority 3 — FOOD
            if (containsAny(lower, FOOD_KEYWORDS))      return TransactionCategory.FOOD;
            // Priority 4 — SHOPPING
            if (containsAny(lower, SHOPPING_KEYWORDS))  return TransactionCategory.SHOPPING;
            // Priority 5 — TRANSPORT
            if (containsAny(lower, TRANSPORT_KEYWORDS)) return TransactionCategory.TRANSPORT;
            // Priority 6 — BILLS
            if (containsAny(lower, BILLS_KEYWORDS))     return TransactionCategory.BILLS;
            // Priority 7 — ENTERTAINMENT
            if (containsAny(lower, ENTERTAINMENT_KEYWORDS)) return TransactionCategory.ENTERTAINMENT;
        }

        // Rule 2 (fallback for TRANSFER with no keyword match)
        if (type == Transaction.TransactionType.TRANSFER) {
            return TransactionCategory.TRANSFER;
        }

        // Rule 8 — OTHER: safe fallback
        return TransactionCategory.OTHER;
    }

    /**
     * Returns true if the haystack string contains any of the given needles as substrings.
     */
    private boolean containsAny(String haystack, List<String> needles) {
        for (String needle : needles) {
            if (haystack.contains(needle)) {
                return true;
            }
        }
        return false;
    }
}
