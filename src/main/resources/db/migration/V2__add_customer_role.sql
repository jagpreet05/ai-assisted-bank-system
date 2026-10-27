-- ============================================================
-- V2__add_customer_role.sql
-- Bank System MVP — Add role column to customers table
-- Adds role column defaulting to 'CUSTOMER' for existing and new rows.
-- ============================================================

ALTER TABLE customers
ADD COLUMN role VARCHAR(20) NOT NULL DEFAULT 'CUSTOMER';
