package com.bankingsystem.banksystem.repository;

import com.bankingsystem.banksystem.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Spring Data JPA repository for {@link Customer} entities.
 */
@Repository
public interface CustomerRepository extends JpaRepository<Customer, Long> {

    /**
     * Finds a customer by normalized email address.
     *
     * @param email normalized email
     * @return an Optional containing the Customer if found
     */
    Optional<Customer> findByEmail(String email);

    /**
     * Checks if a customer already exists with the given email.
     *
     * @param email normalized email to check
     * @return true if an existing customer has this email
     */
    boolean existsByEmail(String email);

    /**
     * Finds customers filtered by onboarding status.
     *
     * @param onboardingStatus target onboarding status
     * @return list of matching customers
     */
    java.util.List<Customer> findByOnboardingStatus(Customer.OnboardingStatus onboardingStatus);
}

