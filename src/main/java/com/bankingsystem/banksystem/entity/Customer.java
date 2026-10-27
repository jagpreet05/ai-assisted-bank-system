package com.bankingsystem.banksystem.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Customer — JPA entity mapped to the {@code customers} table.
 *
 * <p>This class represents a registered user of the banking application.
 * The schema it maps to is documented in {@code docs/database-design.md}.
 *
 * <p><b>Table creation:</b> This entity does NOT create or modify the database
 * table. {@code spring.jpa.hibernate.ddl-auto=validate} means Hibernate will
 * only validate this mapping against the existing schema at startup.
 * The {@code customers} table must be created by a Flyway migration script
 * in a later step before the application can be started with a live database.
 *
 * <p><b>Password storage:</b> The {@code passwordHash} field stores a
 * BCrypt hash only. Plaintext passwords are never stored or logged.
 */
@Entity
/*
 * @Entity
 *   Marks this class as a JPA-managed persistent entity.
 *   Hibernate scans for all @Entity classes in the base package
 *   (com.bankingsystem.banksystem) and registers them with the
 *   EntityManagerFactory on startup.
 */
@Table(name = "customers")
/*
 * @Table(name = "customers")
 *   Maps this entity to the "customers" table in the database.
 *   Without this annotation Hibernate would derive the table name from the
 *   class name ("Customer"), which would not match our schema convention.
 */
public class Customer {

    // -----------------------------------------------------------------
    // Onboarding status
    // -----------------------------------------------------------------

    /**
     * The three possible onboarding states for a customer account.
     *
     * <p>Using a Java enum rather than a plain String field enforces the
     * allowed values at compile time and prevents accidental typos.
     * {@code @Enumerated(EnumType.STRING)} stores the enum constant name
     * (e.g. {@code "PENDING"}) as text in the {@code onboarding_status}
     * VARCHAR(20) column, rather than a fragile ordinal integer.
     */
    public enum OnboardingStatus {
        /**
         * Registration received; the account is awaiting simulated approval.
         * This is the initial state assigned when a customer registers.
         */
        PENDING,

        /**
         * The customer has been approved (simulated).
         * They may log in and open bank accounts.
         */
        APPROVED,

        /**
         * The customer's registration was rejected (simulated).
         * They cannot log in or open accounts.
         */
        REJECTED
    }

    /**
     * User roles for role-based access control (RBAC).
     */
    public enum Role {
        CUSTOMER,
        ADMIN
    }

    // -----------------------------------------------------------------
    // Fields
    // -----------------------------------------------------------------

    @Id
    /*
     * @Id
     *   Designates this field as the entity's primary key.
     *   JPA requires exactly one @Id per entity.
     */
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    /*
     * @GeneratedValue(strategy = GenerationType.IDENTITY)
     *   Tells Hibernate to delegate primary-key generation to the database's
     *   AUTO_INCREMENT mechanism (MySQL/TiDB syntax: BIGINT AUTO_INCREMENT).
     *   This is the correct strategy for TiDB and MySQL — Hibernate issues an
     *   INSERT and then reads back the generated key with LAST_INSERT_ID().
     *
     *   GenerationType.SEQUENCE is the alternative (uses a DB sequence object)
     *   but is less natural for MySQL/TiDB, which natively support AUTO_INCREMENT.
     */
    @Column(name = "customer_id")
    /*
     * @Column(name = "customer_id")
     *   Maps this Java field to the "customer_id" column.
     *   The Java naming convention (camelCase) differs from the SQL convention
     *   (snake_case), so the explicit mapping is necessary.
     */
    private Long customerId;

    @Column(name = "full_name", nullable = false, length = 100)
    /*
     * nullable = false  → Hibernate includes NOT NULL in generated DDL and
     *                     validates the field is set before any INSERT.
     * length = 100      → Maps to VARCHAR(100); Hibernate uses this for DDL
     *                     generation and Bean Validation integration.
     */
    private String fullName;

    @Column(name = "email", nullable = false, length = 255, unique = true)
    /*
     * unique = true  → Hibernate adds a UNIQUE constraint in generated DDL.
     *                  The actual enforcement at runtime comes from the
     *                  database-level UNIQUE index on the column.
     */
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    /*
     * This field must only ever contain a BCrypt (or equivalent) hash.
     * Never assign a plaintext password to this field.
     */
    private String passwordHash;

    @Column(name = "phone", nullable = true, length = 20)
    /*
     * nullable = true is the default and is written here explicitly for
     * clarity, making it obvious that phone is intentionally optional.
     */
    private String phone;

    @Enumerated(EnumType.STRING)
    /*
     * @Enumerated(EnumType.STRING)
     *   Stores the enum constant name as a String in the database column.
     *   Example: OnboardingStatus.PENDING is stored as "PENDING".
     *
     *   The alternative, EnumType.ORDINAL, stores the integer position (0, 1, 2).
     *   Ordinal is brittle — inserting a new constant in the middle of the enum
     *   would silently corrupt every existing row. STRING is always preferred
     *   for readable, stable storage.
     */
    @Column(name = "onboarding_status", nullable = false, length = 20)
    private OnboardingStatus onboardingStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private Role role = Role.CUSTOMER;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    // -----------------------------------------------------------------
    // Lifecycle Callbacks
    // -----------------------------------------------------------------

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
        if (this.onboardingStatus == null) {
            this.onboardingStatus = OnboardingStatus.PENDING;
        }
        if (this.role == null) {
            this.role = Role.CUSTOMER;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    // -----------------------------------------------------------------
    // Constructors
    // -----------------------------------------------------------------

    /**
     * No-argument constructor required by the JPA specification.
     *
     * <p>JPA providers (Hibernate) use reflection to instantiate entities
     * when loading rows from the database. They require a no-arg constructor
     * to be present. It is {@code protected} rather than {@code public} to
     * discourage direct instantiation from application code — callers should
     * use the parameterised constructor below.
     */
    protected Customer() {
        // Required by JPA; not intended for direct use in application code.
    }

    /**
     * Application constructor — creates a new, unsaved Customer.
     *
     * <p>{@code customerId}, {@code createdAt}, and {@code updatedAt} are
     * intentionally excluded: {@code customerId} is generated by the database,
     * and the two timestamps should be set by the service layer immediately
     * before persisting.
     *
     * @param fullName          customer's display name (max 100 chars)
     * @param email             unique login email address (max 255 chars)
     * @param passwordHash      BCrypt hash of the customer's password — never plaintext
     * @param phone             optional phone number (max 20 chars); may be {@code null}
     * @param onboardingStatus  initial onboarding state; typically {@link OnboardingStatus#PENDING}
     */
    public Customer(String fullName,
                    String email,
                    String passwordHash,
                    String phone,
                    OnboardingStatus onboardingStatus) {
        this.fullName          = fullName;
        this.email             = email;
        this.passwordHash      = passwordHash;
        this.phone             = phone;
        this.onboardingStatus  = onboardingStatus;
        this.role              = Role.CUSTOMER;
    }

    public Customer(String fullName,
                    String email,
                    String passwordHash,
                    String phone,
                    OnboardingStatus onboardingStatus,
                    Role role) {
        this.fullName          = fullName;
        this.email             = email;
        this.passwordHash      = passwordHash;
        this.phone             = phone;
        this.onboardingStatus  = onboardingStatus;
        this.role              = role != null ? role : Role.CUSTOMER;
    }

    // -----------------------------------------------------------------
    // Getters and setters
    // -----------------------------------------------------------------

    /** Returns the database-generated primary key, or {@code null} if not yet persisted. */
    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        this.customerId = customerId;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    /**
     * Returns the stored password hash.
     * The returned value is always a hash — never a plaintext password.
     */
    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public OnboardingStatus getOnboardingStatus() {
        return onboardingStatus;
    }

    public void setOnboardingStatus(OnboardingStatus onboardingStatus) {
        this.onboardingStatus = onboardingStatus;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role != null ? role : Role.CUSTOMER;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * Sets the creation timestamp.
     * This should be called exactly once, immediately before the first
     * {@code EntityManager.persist()} call, and never again.
     */
    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    // -----------------------------------------------------------------
    // toString — safe for logging (password hash is included
    // intentionally since it is not the plaintext password, but can be
    // removed if log hygiene policies require it)
    // -----------------------------------------------------------------

    @Override
    public String toString() {
        return "Customer{" +
               "customerId="         + customerId         +
               ", fullName='"        + fullName           + '\'' +
               ", email='"           + email              + '\'' +
               ", phone='"           + phone              + '\'' +
               ", onboardingStatus=" + onboardingStatus   +
               ", role="             + role               +
               ", createdAt="        + createdAt          +
               ", updatedAt="        + updatedAt          +
               '}';
        // passwordHash is intentionally omitted from toString to avoid
        // accidental hash exposure in application logs.
    }
}
