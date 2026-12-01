package com.bankingsystem.banksystem.security;

import com.bankingsystem.banksystem.entity.Customer;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = "test-secret-key-must-be-at-least-256-bits-long-for-hmac-sha-256!";
    private static final long EXPIRATION_MS = 3600000; // 1 hour

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(SECRET, EXPIRATION_MS);
    }

    @Test
    @DisplayName("generateToken and extractClaims work as expected with valid claims")
    void generateToken_ProducesValidTokenWithExpectedClaims() {
        Customer customer = new Customer(
                "John Doe",
                "john.doe@example.com",
                "hash",
                "+123456789",
                Customer.OnboardingStatus.APPROVED,
                Customer.Role.CUSTOMER
        );
        // Emulate saved entity with ID
        customer.setCreatedAt(Instant.now());

        String token = jwtService.generateToken(customer);

        assertThat(token).isNotBlank();
        assertThat(jwtService.isTokenValid(token)).isTrue();
        assertThat(jwtService.extractEmail(token)).isEqualTo("john.doe@example.com");
        assertThat(jwtService.extractRole(token)).isEqualTo("CUSTOMER");
    }

    @Test
    @DisplayName("isTokenValid returns false on malformed token")
    void isTokenValid_ReturnsFalseOnMalformedToken() {
        assertThat(jwtService.isTokenValid("not-a-valid-jwt")).isFalse();
    }

    @Test
    @DisplayName("isTokenValid returns false on expired token")
    void isTokenValid_ReturnsFalseOnExpiredToken() {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        String expiredToken = Jwts.builder()
                .subject("expired@example.com")
                .issuedAt(Date.from(Instant.now().minusSeconds(3600)))
                .expiration(Date.from(Instant.now().minusSeconds(1800))) // expired 30 mins ago
                .signWith(key)
                .compact();

        assertThat(jwtService.isTokenValid(expiredToken)).isFalse();
    }

    @Test
    @DisplayName("isTokenValid returns false on invalid signature")
    void isTokenValid_ReturnsFalseOnInvalidSignature() {
        String differentSecret = "different-secret-key-that-is-also-at-least-256-bits-long!";
        SecretKey otherKey = Keys.hmacShaKeyFor(differentSecret.getBytes(StandardCharsets.UTF_8));

        String tokenWithDifferentSignature = Jwts.builder()
                .subject("tampered@example.com")
                .issuedAt(Date.from(Instant.now()))
                .expiration(Date.from(Instant.now().plusSeconds(3600)))
                .signWith(otherKey)
                .compact();

        assertThat(jwtService.isTokenValid(tokenWithDifferentSignature)).isFalse();
    }

    @Test
    @DisplayName("Throws IllegalStateException when secret is missing or too short")
    void constructor_ThrowsOnInvalidSecret() {
        JwtService invalidService = new JwtService("", EXPIRATION_MS);
        Customer customer = new Customer("A", "a@b.com", "h", null, Customer.OnboardingStatus.APPROVED);

        assertThatThrownBy(() -> invalidService.generateToken(customer))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT signing secret is not configured");
    }

    @Test
    @DisplayName("Startup validation fails fast when JWT_SECRET is missing or shorter than 32 bytes")
    void validateSigningKeyOnStartup_ThrowsOnMissingOrShortSecret() {
        JwtService missingSecretService = new JwtService("", EXPIRATION_MS);
        JwtService shortSecretService = new JwtService("too-short-secret", EXPIRATION_MS);

        assertThatThrownBy(missingSecretService::validateSigningKeyOnStartup)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT signing secret is not configured");

        assertThatThrownBy(shortSecretService::validateSigningKeyOnStartup)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("256 bits");
    }

    @Test
    @DisplayName("Startup validation succeeds when JWT_SECRET is at least 32 bytes")
    void validateSigningKeyOnStartup_SucceedsOnValidSecret() {
        jwtService.validateSigningKeyOnStartup();
    }
}
