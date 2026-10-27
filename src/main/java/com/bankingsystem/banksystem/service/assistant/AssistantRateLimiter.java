package com.bankingsystem.banksystem.service.assistant;

import com.bankingsystem.banksystem.exception.RateLimitExceededException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory sliding-window rate limiter per authenticated customer.
 *
 * <p>Prevents flooding and abusive automated usage of the LLM provider.
 * Thread-safe and self-evicting.
 */
@Component
public class AssistantRateLimiter {

    private final int maxRequestsPerMinute;
    private final Map<Long, Deque<Instant>> userRequestHistory = new ConcurrentHashMap<>();

    public AssistantRateLimiter(
            @Value("${assistant.rate-limit.requests-per-minute:10}") int maxRequestsPerMinute) {
        this.maxRequestsPerMinute = maxRequestsPerMinute;
    }

    /**
     * Checks whether the given customer has exceeded their rate limit.
     *
     * @param customerId ID of the authenticated customer
     * @throws RateLimitExceededException if the limit is exceeded
     */
    public void checkRateLimit(Long customerId) {
        if (customerId == null) {
            return;
        }

        Instant now = Instant.now();
        Instant windowStart = now.minusSeconds(60);

        Deque<Instant> timestamps = userRequestHistory.computeIfAbsent(customerId, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            // Evict timestamps older than 60 seconds
            while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(windowStart)) {
                timestamps.pollFirst();
            }

            if (timestamps.size() >= maxRequestsPerMinute) {
                throw new RateLimitExceededException(
                        "Rate limit exceeded: You have sent too many assistant requests. "
                        + "Please wait a minute before trying again."
                );
            }

            timestamps.addLast(now);
        }
    }

    /**
     * Clears rate limit state (helpful for testing).
     */
    public void reset() {
        userRequestHistory.clear();
    }

    public int getMaxRequestsPerMinute() {
        return maxRequestsPerMinute;
    }
}
