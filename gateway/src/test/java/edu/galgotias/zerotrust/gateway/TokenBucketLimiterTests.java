package edu.galgotias.zerotrust.gateway;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.galgotias.zerotrust.gateway.ratelimit.TokenBucketLimiter;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class TokenBucketLimiterTests {

    @Test
    void allowsUpToCapacityThenBlocks() {
        AtomicLong clock = new AtomicLong(0);
        TokenBucketLimiter limiter = new TokenBucketLimiter(3, 1.0, clock::get);
        assertTrue(limiter.allow("a"));
        assertTrue(limiter.allow("a"));
        assertTrue(limiter.allow("a"));
        assertFalse(limiter.allow("a"));
    }

    @Test
    void refillsOverTime() {
        AtomicLong clock = new AtomicLong(0);
        TokenBucketLimiter limiter = new TokenBucketLimiter(2, 1.0, clock::get);
        assertTrue(limiter.allow("a"));
        assertTrue(limiter.allow("a"));
        assertFalse(limiter.allow("a"));
        clock.addAndGet(1000);
        assertTrue(limiter.allow("a"));
        assertFalse(limiter.allow("a"));
    }

    @Test
    void neverRefillsPastCapacity() {
        AtomicLong clock = new AtomicLong(0);
        TokenBucketLimiter limiter = new TokenBucketLimiter(2, 1.0, clock::get);
        clock.addAndGet(60_000);
        assertTrue(limiter.allow("a"));
        assertTrue(limiter.allow("a"));
        assertFalse(limiter.allow("a"));
    }

    @Test
    void keysAreIndependent() {
        AtomicLong clock = new AtomicLong(0);
        TokenBucketLimiter limiter = new TokenBucketLimiter(1, 0.0, clock::get);
        assertTrue(limiter.allow("a"));
        assertFalse(limiter.allow("a"));
        assertTrue(limiter.allow("b"));
    }
}
