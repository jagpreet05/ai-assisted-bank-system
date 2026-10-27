-- ============================================================
-- V4__support_deposits_and_welcome_bonus.sql
-- Bank System MVP — Support Deposits and Welcome Bonus in Ledger
-- Makes source_account_id nullable for non-transfer funding
-- and adds transaction_type column.
-- ============================================================

ALTER TABLE transactions
MODIFY COLUMN source_account_id BIGINT NULL;

ALTER TABLE transactions
ADD COLUMN transaction_type VARCHAR(20) NOT NULL DEFAULT 'TRANSFER';

CREATE INDEX idx_transactions_type ON transactions (transaction_type);
