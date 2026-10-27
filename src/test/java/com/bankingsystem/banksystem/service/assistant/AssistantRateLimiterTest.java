package com.bankingsystem.banksystem.service.assistant;

import com.bankingsystem.banksystem.exception.RateLimitExceededException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AssistantRateLimiterTest {

    private AssistantRateLimiter rateLimiter;

    @BeforeEach
    void setUp() {
        // Configure limit to 3 requests per minute for testing
        rateLimiter = new AssistantRateLimiter(3);
    }

    @Test
    @DisplayName("Requests within limit are permitted")
    void withinLimit_Allowed() {
        assertThatCode(() -> {
            rateLimiter.checkRateLimit(1L);
            rateLimiter.checkRateLimit(1L);
            rateLimiter.checkRateLimit(1L);
        }).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Exceeding limit throws RateLimitExceededException")
    void exceedingLimit_ThrowsRateLimitExceededException() {
        rateLimiter.checkRateLimit(1L);
        rateLimiter.checkRateLimit(1L);
        rateLimiter.checkRateLimit(1L);

        assertThatThrownBy(() -> rateLimiter.checkRateLimit(1L))
                .isInstanceOf(RateLimitExceededException.class)
                .hasMessageContaining("Rate limit exceeded");
    }

    @Test
    @DisplayName("Different customers have independent limits")
    void differentCustomers_IndependentLimits() {
        rateLimiter.checkRateLimit(1L);
        rateLimiter.checkRateLimit(1L);
        rateLimiter.checkRateLimit(1L);

        // Customer 2 should still be allowed
        assertThatCode(() -> {
            rateLimiter.checkRateLimit(2L);
            rateLimiter.checkRateLimit(2L);
        }).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Reset clears rate limit history")
    void reset_ClearsHistory() {
        rateLimiter.checkRateLimit(1L);
        rateLimiter.checkRateLimit(1L);
        rateLimiter.checkRateLimit(1L);

        rateLimiter.reset();

        assertThatCode(() -> rateLimiter.checkRateLimit(1L)).doesNotThrowAnyException();
    }
}
