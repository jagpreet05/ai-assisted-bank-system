package com.bankingsystem.banksystem.analyzer;

import com.bankingsystem.banksystem.entity.Account;
import com.bankingsystem.banksystem.entity.Customer;
import com.bankingsystem.banksystem.entity.Transaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link TransactionCategorizer}.
 *
 * Covers every category, the OTHER fallback, INCOME assignment for DEPOSIT/WELCOME_BONUS,
 * and priority ordering when multiple keywords could match.
 */
class TransactionCategorizerTest {

    private TransactionCategorizer categorizer;

    @BeforeEach
    void setUp() {
        categorizer = new TransactionCategorizer();
    }

    // -------------------------------------------------------------------------
    // INCOME tests (type-driven, highest priority)
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("DEPOSIT transaction is always INCOME regardless of description")
    void deposit_IsAlwaysIncome() {
        Transaction tx = buildTransfer(Transaction.TransactionType.DEPOSIT, "Admin deposit");
        assertThat(categorizer.categorize(tx)).isEqualTo(TransactionCategory.INCOME);
    }

    @Test
    @DisplayName("WELCOME_BONUS transaction is always INCOME")
    void welcomeBonus_IsAlwaysIncome() {
        Transaction tx = buildTransfer(Transaction.TransactionType.WELCOME_BONUS, "Welcome bonus credit");
        assertThat(categorizer.categorize(tx)).isEqualTo(TransactionCategory.INCOME);
    }

    @Test
    @DisplayName("DEPOSIT with food keyword description is still INCOME (type rule wins)")
    void deposit_WithFoodKeyword_IsStillIncome() {
        Transaction tx = buildTransfer(Transaction.TransactionType.DEPOSIT, "food purchase refund");
        assertThat(categorizer.categorize(tx)).isEqualTo(TransactionCategory.INCOME);
    }

    // -------------------------------------------------------------------------
    // FOOD category
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("TRANSFER with 'food' in description → FOOD")
    void transfer_WithFoodKeyword_IsFood() {
        assertCategory("payment for food", TransactionCategory.FOOD);
    }

    @Test
    @DisplayName("TRANSFER with 'grocery' → FOOD")
    void transfer_WithGrocery_IsFood() {
        assertCategory("grocery shopping", TransactionCategory.FOOD);
    }

    @Test
    @DisplayName("TRANSFER with 'restaurant' → FOOD")
    void transfer_WithRestaurant_IsFood() {
        assertCategory("Restaurant dinner", TransactionCategory.FOOD);
    }

    @Test
    @DisplayName("TRANSFER with 'zomato' → FOOD")
    void transfer_WithZomato_IsFood() {
        assertCategory("Zomato order payment", TransactionCategory.FOOD);
    }

    @Test
    @DisplayName("FOOD keyword matching is case-insensitive")
    void food_KeywordMatchIsCaseInsensitive() {
        assertCategory("FOOD delivery", TransactionCategory.FOOD);
    }

    // -------------------------------------------------------------------------
    // SHOPPING category
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("TRANSFER with 'shopping' → SHOPPING")
    void transfer_WithShopping_IsShopping() {
        assertCategory("online shopping", TransactionCategory.SHOPPING);
    }

    @Test
    @DisplayName("TRANSFER with 'amazon' → SHOPPING")
    void transfer_WithAmazon_IsShopping() {
        assertCategory("Amazon purchase", TransactionCategory.SHOPPING);
    }

    @Test
    @DisplayName("TRANSFER with 'mall' → SHOPPING")
    void transfer_WithMall_IsShopping() {
        assertCategory("Visited the mall", TransactionCategory.SHOPPING);
    }

    // -------------------------------------------------------------------------
    // TRANSPORT category
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("TRANSFER with 'uber' → TRANSPORT")
    void transfer_WithUber_IsTransport() {
        assertCategory("Uber ride payment", TransactionCategory.TRANSPORT);
    }

    @Test
    @DisplayName("TRANSFER with 'petrol' → TRANSPORT")
    void transfer_WithPetrol_IsTransport() {
        assertCategory("petrol refill", TransactionCategory.TRANSPORT);
    }

    @Test
    @DisplayName("TRANSFER with 'metro' → TRANSPORT")
    void transfer_WithMetro_IsTransport() {
        assertCategory("metro card recharge", TransactionCategory.TRANSPORT);
    }

    // -------------------------------------------------------------------------
    // BILLS category
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("TRANSFER with 'electricity' → BILLS")
    void transfer_WithElectricity_IsBills() {
        assertCategory("Electricity bill payment", TransactionCategory.BILLS);
    }

    @Test
    @DisplayName("TRANSFER with 'subscription' → BILLS")
    void transfer_WithSubscription_IsBills() {
        assertCategory("Monthly subscription", TransactionCategory.BILLS);
    }

    @Test
    @DisplayName("TRANSFER with 'rent' → BILLS")
    void transfer_WithRent_IsBills() {
        assertCategory("Monthly rent payment", TransactionCategory.BILLS);
    }

    // -------------------------------------------------------------------------
    // ENTERTAINMENT category
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("TRANSFER with 'movie' → ENTERTAINMENT")
    void transfer_WithMovie_IsEntertainment() {
        assertCategory("movie ticket", TransactionCategory.ENTERTAINMENT);
    }

    @Test
    @DisplayName("TRANSFER with 'netflix' → ENTERTAINMENT")
    void transfer_WithNetflix_IsEntertainment() {
        assertCategory("Netflix monthly charge", TransactionCategory.ENTERTAINMENT);
    }

    @Test
    @DisplayName("TRANSFER with 'gym' → ENTERTAINMENT")
    void transfer_WithGym_IsEntertainment() {
        assertCategory("gym membership", TransactionCategory.ENTERTAINMENT);
    }

    // -------------------------------------------------------------------------
    // TRANSFER fallback (no keyword matches)
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("TRANSFER with non-matching description → TRANSFER")
    void transfer_WithGenericDescription_IsTransfer() {
        assertCategory("Payment to friend", TransactionCategory.TRANSFER);
    }

    @Test
    @DisplayName("TRANSFER with null description → TRANSFER")
    void transfer_WithNullDescription_IsTransfer() {
        Transaction tx = buildTransfer(Transaction.TransactionType.TRANSFER, null);
        assertThat(categorizer.categorize(tx)).isEqualTo(TransactionCategory.TRANSFER);
    }

    @Test
    @DisplayName("TRANSFER with blank description → TRANSFER")
    void transfer_WithBlankDescription_IsTransfer() {
        Transaction tx = buildTransfer(Transaction.TransactionType.TRANSFER, "   ");
        assertThat(categorizer.categorize(tx)).isEqualTo(TransactionCategory.TRANSFER);
    }

    // -------------------------------------------------------------------------
    // OTHER fallback
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("Null transaction → OTHER")
    void nullTransaction_IsOther() {
        assertThat(categorizer.categorize(null)).isEqualTo(TransactionCategory.OTHER);
    }

    // -------------------------------------------------------------------------
    // Priority ordering — FOOD wins over SHOPPING when both keywords present
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("Description with food AND shopping keywords → FOOD wins (higher priority)")
    void foodBeforeShopping_FoodWins() {
        // "food" appears before "shopping" in priority table
        assertCategory("food shopping", TransactionCategory.FOOD);
    }

    @Test
    @DisplayName("Description with transport AND bills keywords → TRANSPORT wins (higher priority)")
    void transportBeforeBills_TransportWins() {
        // "metro" is TRANSPORT, "recharge" is BILLS — TRANSPORT is evaluated first
        assertCategory("metro recharge", TransactionCategory.TRANSPORT);
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private void assertCategory(String description, TransactionCategory expected) {
        Transaction tx = buildTransfer(Transaction.TransactionType.TRANSFER, description);
        assertThat(categorizer.categorize(tx)).isEqualTo(expected);
    }

    private Transaction buildTransfer(Transaction.TransactionType type, String description) {
        Customer customer = new Customer("Test User", "test@bank.com", "hash", null, Customer.OnboardingStatus.APPROVED, Customer.Role.CUSTOMER);

        Account account = new Account(customer, "100000000001", Account.AccountType.SAVINGS, new java.math.BigDecimal("100.00"), Account.AccountStatus.ACTIVE);

        Transaction tx = new Transaction(
                "TXN-test-ref",
                account,
                account,
                new java.math.BigDecimal("100.00"),
                Transaction.TransactionStatus.SUCCESS,
                description,
                type
        );
        return tx;
    }
}
