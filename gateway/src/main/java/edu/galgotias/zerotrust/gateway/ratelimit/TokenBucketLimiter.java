package edu.galgotias.zerotrust.gateway.ratelimit;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

public class TokenBucketLimiter {

    private final int capacity;
    private final double refillPerSecond;
    private final LongSupplier clockMillis;
    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();

    public TokenBucketLimiter(int capacity, double refillPerSecond, LongSupplier clockMillis) {
        this.capacity = capacity;
        this.refillPerSecond = refillPerSecond;
        this.clockMillis = clockMillis;
    }

    public boolean allow(String key) {
        long now = clockMillis.getAsLong();
        Bucket bucket = buckets.computeIfAbsent(key, k -> new Bucket(capacity, now));
        return bucket.take(now, capacity, refillPerSecond);
    }

    private static final class Bucket {

        private double tokens;
        private long lastMillis;

        Bucket(double tokens, long lastMillis) {
            this.tokens = tokens;
            this.lastMillis = lastMillis;
        }

        synchronized boolean take(long now, int capacity, double refillPerSecond) {
            double elapsedSeconds = Math.max(0, now - lastMillis) / 1000.0;
            tokens = Math.min(capacity, tokens + elapsedSeconds * refillPerSecond);
            lastMillis = now;
            if (tokens >= 1.0) {
                tokens -= 1.0;
                return true;
            }
            return false;
        }
    }
}
