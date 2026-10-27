# Bank System — Database Design

> **Status: planned — no tables or entities have been created yet.**
> This document describes the intended relational schema for the MVP.
> Tables will be created in a later step using Flyway migration scripts.

---

## Table of Contents

1. [Entity-Relationship Overview](#1-entity-relationship-overview)
2. [Table: `customers`](#2-table-customers)
3. [Table: `accounts`](#3-table-accounts)
4. [Table: `transactions`](#4-table-transactions)
5. [Relationship: Customers, Accounts, and Transactions](#5-relationship-customers-accounts-and-transactions)
6. [Constraints and referential integrity](#6-constraints-and-referential-integrity)
7. [Why DECIMAL for monetary values](#7-why-decimal-for-monetary-values)
8. [Normalization rationale](#8-normalization-rationale)
9. [Simulated onboarding — no real KYC](#9-simulated-onboarding--no-real-kyc)
10. [MVP design decisions to revisit before scaling](#10-mvp-design-decisions-to-revisit-before-scaling)

---

## 1. Entity-Relationship Overview

```
customers                          accounts                              transactions
──────────────────────────────     ──────────────────────────────────    ─────────────────────────────────────
customer_id   PK  BIGINT           account_id      PK  BIGINT            transaction_id         PK  BIGINT
full_name         VARCHAR(100)     customer_id     FK  BIGINT            transaction_reference  UQ  VARCHAR(64)
email             VARCHAR(255)     account_number      VARCHAR(20)       source_account_id      FK  BIGINT
password_hash     VARCHAR(255)     account_type        VARCHAR(20)       destination_account_id FK  BIGINT
phone             VARCHAR(20)      balance             DECIMAL(19,2)     amount                     DECIMAL(19,2)
onboarding_status VARCHAR(20)      status              VARCHAR(20)       status                     VARCHAR(20)
role              VARCHAR(20)      created_at          TIMESTAMP         description                VARCHAR(255)
created_at        TIMESTAMP        updated_at          TIMESTAMP         created_at                 TIMESTAMP
updated_at        TIMESTAMP
       |                                   ^                                     ^
       | 1                                 | 1                                   | 1
       |                                   | (source)                            | (destination)
       v N                                 +───────────────── N ─────────────────+
   (one customer holds many accounts)
```

One `customers` row may be referenced by **zero or more** `accounts` rows.
Each `accounts` row references exactly **one** `customers` row.
Each `transactions` row references exactly **one** source `accounts` row and **one** destination `accounts` row.

---

## 2. Table: `customers`

Stores one record per registered user of the banking application.

| Column              | Type           | Constraints                 | Notes                                      |
|---------------------|----------------|-----------------------------|--------------------------------------------|
| `customer_id`       | `BIGINT`       | PRIMARY KEY, AUTO_INCREMENT | Surrogate key; never exposed in URLs       |
| `full_name`         | `VARCHAR(100)` | NOT NULL                    | Display name; not used for authentication  |
| `email`             | `VARCHAR(255)` | NOT NULL, UNIQUE            | Login identifier; must be unique globally  |
| `password_hash`     | `VARCHAR(255)` | NOT NULL                    | BCrypt hash only — plaintext never stored  |
| `phone`             | `VARCHAR(20)`  | NULL allowed                | Optional contact number                    |
| `onboarding_status` | `VARCHAR(20)`  | NOT NULL                    | See allowed values below                   |
| `role`              | `VARCHAR(20)`  | NOT NULL, default 'CUSTOMER'| CUSTOMER or ADMIN                          |
| `created_at`        | `TIMESTAMP`    | NOT NULL, default NOW()     | Set once on INSERT, never updated          |
| `updated_at`        | `TIMESTAMP`    | NOT NULL, default NOW()     | Updated on every modification              |

### `onboarding_status` allowed values

| Value      | Meaning                                                    |
|------------|------------------------------------------------------------|
| `PENDING`  | Registration received; awaiting simulated approval         |
| `APPROVED` | Customer may log in and open accounts                      |
| `REJECTED` | Registration denied; customer cannot access the system     |

All status transitions are enforced in the application layer for the MVP.
A `CHECK` constraint or enum column can be added later.

---

## 3. Table: `accounts`

Stores one record per bank account. A customer may hold multiple accounts
(e.g., one savings account today, with additional types added in later steps).

| Column           | Type            | Constraints                 | Notes                                          |
|------------------|-----------------|-----------------------------|------------------------------------------------|
| `account_id`     | `BIGINT`        | PRIMARY KEY, AUTO_INCREMENT | Surrogate key                                  |
| `customer_id`    | `BIGINT`        | NOT NULL, FOREIGN KEY       | References `customers.customer_id`             |
| `account_number` | `VARCHAR(20)`   | NOT NULL, UNIQUE            | Human-readable identifier shown to the user    |
| `account_type`   | `VARCHAR(20)`   | NOT NULL                    | See allowed values below                       |
| `balance`        | `DECIMAL(19,2)` | NOT NULL, CHECK >= 0        | Current available balance in the base currency |
| `status`         | `VARCHAR(20)`   | NOT NULL                    | See allowed values below                       |
| `created_at`     | `TIMESTAMP`     | NOT NULL, default NOW()     | Set once on INSERT                             |
| `updated_at`     | `TIMESTAMP`     | NOT NULL, default NOW()     | Updated on every modification                  |

### `account_type` allowed values (MVP)

| Value     | Meaning                  |
|-----------|--------------------------|
| `SAVINGS` | Standard savings account |

Additional types (CURRENT, FIXED_DEPOSIT, etc.) can be introduced in later steps.

### `status` allowed values

| Value    | Meaning                                                       |
|----------|---------------------------------------------------------------|
| `ACTIVE` | Normal operating state; deposits and withdrawals permitted    |
| `FROZEN` | Temporarily restricted; read-only; no transactions permitted  |
| `CLOSED` | Permanently closed; balance must be zero before this is set   |

---

## 4. Table: `transactions`

Stores an immutable ledger record for every fund movement (transfer, welcome credit, or deposit).

| Column                   | Type            | Constraints                 | Notes                                                    |
|--------------------------|-----------------|-----------------------------|----------------------------------------------------------|
| `transaction_id`         | `BIGINT`        | PRIMARY KEY, AUTO_INCREMENT | Surrogate key                                            |
| `transaction_reference`  | `VARCHAR(64)`   | NOT NULL, UNIQUE            | Human/API reference (e.g. `TXN-...`, `WB-...`, `DEP-...`)|
| `source_account_id`      | `BIGINT`        | NULL allowed, FOREIGN KEY   | References debited account; NULL for deposits/bonuses    |
| `destination_account_id` | `BIGINT`        | NOT NULL, FOREIGN KEY       | References credited `accounts.account_id`                |
| `amount`                 | `DECIMAL(19,2)` | NOT NULL, CHECK > 0         | Positive monetary amount in base currency                |
| `status`                 | `VARCHAR(20)`   | NOT NULL                    | `SUCCESS` (or `FAILED`)                                  |
| `transaction_type`       | `VARCHAR(20)`   | NOT NULL, default 'TRANSFER'| `TRANSFER`, `WELCOME_BONUS`, or `DEPOSIT`                |
| `description`            | `VARCHAR(255)`  | NULL allowed                | Audit memo (e.g. "Welcome bonus credit")                 |
| `created_at`             | `TIMESTAMP`     | NOT NULL, default NOW()     | Ledger transaction creation timestamp                    |

---

## 5. Relationship: Customers, Accounts, and Transactions

```
customers.customer_id ─────(1:N)────► accounts.customer_id
accounts.account_id   ─────(1:N)────► transactions.source_account_id
accounts.account_id   ─────(1:N)────► transactions.destination_account_id
```

- **Cardinality:** one-to-many (1:N).
  One customer row may be referenced by any number of account rows.
  An account row always belongs to exactly one customer.

- **Referential integrity:** The foreign key constraint on `accounts.customer_id`
  prevents an account from being created for a non-existent customer.
  It also prevents a customer record from being deleted while they still
  have open accounts (the default `ON DELETE RESTRICT` behaviour in TiDB/MySQL).

- **Why a separate `accounts` table?**
  Embedding account data inside `customers` (e.g. as repeated columns such
  as `account1_balance`, `account2_balance`) would violate First Normal Form
  and make it impossible to represent a customer with more than one account
  without a schema change. The 1:N split into two tables is the standard
  relational solution.

---

## 5. Constraints and referential integrity

| Constraint type      | Column(s)                                         | Effect                                                          |
|----------------------|---------------------------------------------------|-----------------------------------------------------------------|
| PRIMARY KEY          | `customers.customer_id`                           | Uniquely identifies each customer row                           |
| PRIMARY KEY          | `accounts.account_id`                             | Uniquely identifies each account row                            |
| UNIQUE               | `customers.email`                                 | Prevents duplicate registrations with the same email address    |
| UNIQUE               | `accounts.account_number`                         | Ensures no two accounts share the same displayed number         |
| NOT NULL             | Most columns in both tables                       | Prevents incomplete records at the database level               |
| FOREIGN KEY          | `accounts.customer_id` -> `customers.customer_id` | Enforces that every account belongs to a real customer          |
| CHECK (balance >= 0) | `accounts.balance`                                | Rejects any UPDATE that would leave a balance negative          |

Enforcing these constraints at the database level — rather than only in
application code — means data integrity holds even if a future API bug or
a direct SQL script bypasses the Java layer.

---

## 6. Why DECIMAL for monetary values

`balance` is declared as `DECIMAL(19, 2)`.

- **`DECIMAL` is an exact numeric type.**
  It stores values as base-10 digits, not as a binary approximation.
  `DECIMAL(19, 2)` represents amounts up to 9,999,999,999,999,999.99 with
  exactly two decimal places and no rounding error.

- **`FLOAT` and `DOUBLE` are approximate.**
  Binary floating-point arithmetic cannot represent most decimal fractions
  exactly. For example, `0.1 + 0.2` in IEEE 754 double precision equals
  `0.30000000000000004`, not `0.30`. Accumulating this drift across thousands
  of transactions produces wrong balances — unacceptable for financial data.

- **The Java mapping is `java.math.BigDecimal`.**
  `BigDecimal` provides the same exact-decimal arithmetic in the application
  layer, keeping the database value and the in-memory value consistent.

---

## 7. Normalization rationale

The schema applies **Third Normal Form (3NF)**.

- **`customers` stores only customer attributes.**
  Name, email, phone, and onboarding status describe a person.
  Mixing account balances here would duplicate data for a customer with
  multiple accounts and make every balance update touch the customer row.

- **`accounts` stores only account attributes.**
  Balance, account type, and status describe a specific account.
  Every non-key column depends solely on `account_id`, not on any customer
  detail.

- **No redundant columns.**
  Customer data (e.g. `full_name`) is stored once in `customers`. Any query
  that needs both customer name and account balance performs a JOIN on
  `customer_id` rather than duplicating the name in every account row.

**Benefits of separation:**

- A customer's name or email is updated in exactly one place.
- Adding a second account for a customer requires one new row in `accounts`;
  no customer data is touched or duplicated.
- Queries targeting only accounts (e.g. balance reports) do not load
  unnecessary customer data.

---

## 8. Simulated onboarding — no real KYC

The `onboarding_status` column in `customers` models the concept of a
Know Your Customer (KYC) approval workflow found in real banking systems.

> **This is a simulation only.**
> No identity documents are collected, no third-party verification service
> is contacted, and no regulatory compliance is implied or provided.
> The status transitions (PENDING -> APPROVED or REJECTED) are performed
> by the application itself and exist solely to demonstrate a realistic
> account-opening flow in an educational banking project.

---

## 9. MVP design decisions to revisit before scaling

The following choices are appropriate for the MVP but should be reviewed
before the project is used beyond a learning or portfolio context.

| Decision                        | MVP approach                                             | Consider later                                                                                                                                    |
|---------------------------------|----------------------------------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------|
| **Status stored as VARCHAR**    | Simple and human-readable                                | Replace with a database `ENUM` or a lookup table with a FK, enforcing allowed values at the DB level rather than only in application code         |
| **No currency column**          | Balance assumed to be a single base currency (e.g. INR)  | Add `currency_code CHAR(3)` (ISO 4217) and ensure all arithmetic stays within the same denomination                                               |
| **ON DELETE RESTRICT on FK**    | Safest default; prevents orphaned account rows           | Consider `ON DELETE CASCADE` or a soft-delete flag (`deleted_at TIMESTAMP NULL`) if customer deletion must cascade to accounts                    |
| **No audit/transaction table**  | Balance is a mutable snapshot column                     | A production system stores every debit and credit as an immutable ledger row; the balance is derived, not directly stored                         |
| **No extra indexes**            | PK and UNIQUE indexes are adequate for low data volumes  | Add indexes on `accounts.customer_id`, `customers.onboarding_status`, and `accounts.status` as query volume grows                                 |
| **AUTO_INCREMENT BIGINT PKs**   | Works correctly in TiDB for single-region writes         | If multi-region writes are added, consider TiDB's `AUTO_RANDOM` to distribute inserts and avoid write hotspots on the primary key                 |
| **password_hash VARCHAR(255)**  | Accommodates BCrypt output (60 characters)               | If the hashing algorithm changes (e.g. to Argon2), verify the new hash length still fits within the column definition                            |
| **No soft-delete**              | Rows are permanently removed on delete                   | Add `deleted_at TIMESTAMP NULL` to retain historical records and satisfy audit or compliance requirements                                         |
