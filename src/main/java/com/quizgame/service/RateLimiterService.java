package com.quizgame.service;

import com.quizgame.exception.RateLimitExceededException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory sliding-window rate limiter for sensitive endpoints (login and answer submission).
 */
@Service
public class RateLimiterService {

    private final Clock clock;
    private final ConcurrentHashMap<String, Deque<Instant>> buckets = new ConcurrentHashMap<>();

    public RateLimiterService(Clock clock) {
        this.clock = clock;
    }

    public void checkLimit(String key, int maxRequests, Duration window) {
        Instant now = Instant.now(clock);
        Instant cutoff = now.minus(window);

        Deque<Instant> timestamps = buckets.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxRequests) {
                throw new RateLimitExceededException("Rate limit exceeded. Please wait and try again.");
            }
            timestamps.addLast(now);
        }
    }
}
