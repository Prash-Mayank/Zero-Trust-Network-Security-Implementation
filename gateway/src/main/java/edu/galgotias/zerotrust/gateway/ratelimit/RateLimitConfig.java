package edu.galgotias.zerotrust.gateway.ratelimit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RateLimitConfig {

    @Bean
    TokenBucketLimiter tokenBucketLimiter(
            @Value("${gateway.rate-limit.capacity:20}") int capacity,
            @Value("${gateway.rate-limit.refill-per-second:10}") double refillPerSecond) {
        return new TokenBucketLimiter(capacity, refillPerSecond, System::currentTimeMillis);
    }
}
