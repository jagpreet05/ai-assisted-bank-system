-- ============================================================
-- V5__increase_transaction_reference_length.sql
-- Increase transaction_reference capacity from VARCHAR(36) to VARCHAR(64)
-- to safely support prefixed UUID references (e.g. 'DEP-', 'TXN-')
-- ============================================================

ALTER TABLE transactions
MODIFY COLUMN transaction_reference VARCHAR(64) NOT NULL;
