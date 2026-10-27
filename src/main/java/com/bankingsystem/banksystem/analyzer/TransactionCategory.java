package com.bankingsystem.banksystem.analyzer;

/**
 * Deterministic transaction categories used by the rule-based analyzer.
 *
 * <p>Categories are derived from transaction metadata (type, description) using
 * keyword matching. They are analytical labels only — no ledger records are modified.
 *
 * <ul>
 *   <li>FOOD        — food, grocery, restaurant, cafe, dining keywords</li>
 *   <li>SHOPPING    — shopping, purchase, store, mall, retail keywords</li>
 *   <li>TRANSPORT   — transport, taxi, uber, petrol, fuel, toll, metro keywords</li>
 *   <li>BILLS       — bill, utility, electric, water, gas, recharge, subscription keywords</li>
 *   <li>ENTERTAINMENT — entertainment, movie, game, music, streaming, sport keywords</li>
 *   <li>TRANSFER    — any TRANSFER-type ledger entry</li>
 *   <li>INCOME      — DEPOSIT or WELCOME_BONUS ledger entries (money coming in)</li>
 *   <li>OTHER       — safe fallback when no keyword or type rule matches</li>
 * </ul>
 */
public enum TransactionCategory {
    FOOD,
    SHOPPING,
    TRANSPORT,
    BILLS,
    ENTERTAINMENT,
    TRANSFER,
    INCOME,
    OTHER
}
