package com.bankingsystem.banksystem.security;

import com.bankingsystem.banksystem.entity.Customer;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SecurityException;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Service responsible for JWT creation, parsing, and cryptographic verification.
 *
 * <p>Signs tokens with HMAC-SHA256 using the key supplied via {@code JWT_SECRET}.
 */
@Service
public class JwtService {

    private final String secretString;
    private final long expirationMs;

    public JwtService(@Value("${jwt.secret:}") String secretString,
                      @Value("${jwt.expiration-ms:3600000}") long expirationMs) {
        this.secretString = secretString;
        this.expirationMs = expirationMs;
    }

    /**
     * Fails fast on application startup when JWT_SECRET is missing or shorter than 256 bits.
     */
    @PostConstruct
    void validateSigningKeyOnStartup() {
        getSigningKey();
    }

    private SecretKey getSigningKey() {
        if (secretString == null || secretString.trim().isEmpty()) {
            throw new IllegalStateException("JWT signing secret is not configured. Please set JWT_SECRET.");
        }
        byte[] keyBytes = secretString.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            throw new IllegalStateException("JWT signing key must be at least 256 bits (32 bytes) long.");
        }
        return Keys.hmacShaKeyFor(keyBytes);
    }

    /**
     * Generates a signed JWT for the authenticated customer.
     *
     * @param customer customer entity
     * @return signed compact JWT string
     */
    public String generateToken(Customer customer) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("customerId", customer.getCustomerId());
        claims.put("role", customer.getRole().name());
        claims.put("email", customer.getEmail());

        Instant now = Instant.now();
        Instant expiry = now.plusMillis(expirationMs);

        return Jwts.builder()
                .claims(claims)
                .subject(customer.getEmail())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .signWith(getSigningKey())
                .compact();
    }

    public long getExpirationMs() {
        return expirationMs;
    }

    public String extractEmail(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public Long extractCustomerId(String token) {
        Claims claims = extractAllClaims(token);
        Object idObj = claims.get("customerId");
        if (idObj instanceof Number number) {
            return number.longValue();
        }
        return null;
    }

    public String extractRole(String token) {
        Claims claims = extractAllClaims(token);
        return claims.get("role", String.class);
    }

    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    public Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * Validates that the token's signature is authentic, has not expired, and matches the user.
     *
     * @param token JWT string
     * @param userDetails user details from database
     * @return true if valid
     */
    public boolean isTokenValid(String token, UserDetails userDetails) {
        try {
            final String email = extractEmail(token);
            return (email.equals(userDetails.getUsername()) && !isTokenExpired(token));
        } catch (JwtException | IllegalArgumentException ex) {
            return false;
        }
    }

    /**
     * Validates that the token is authentic, unexpired, and properly structured.
     *
     * @param token JWT string
     * @return true if token is cryptographically valid and unexpired
     */
    public boolean isTokenValid(String token) {
        try {
            return !isTokenExpired(token);
        } catch (JwtException | IllegalArgumentException ex) {
            return false;
        }
    }

    private boolean isTokenExpired(String token) {
        return extractClaim(token, Claims::getExpiration).before(new Date());
    }
}
