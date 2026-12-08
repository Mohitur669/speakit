package com.speakit.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Enterprise Rate Limiting Configuration.
 * 
 * Provides distinct bucket configurations based on endpoint sensitivity.
 * - AUTH: Highly restrictive to prevent credential stuffing and brute force.
 * - TTS: Cost-protected bounds for AWS Polly usage.
 * - PUBLIC: Standard sliding window for generic API scraping protection.
 * 
 * Scalability Note: Currently uses ConcurrentHashMap for single-node deployment.
 * For horizontal scaling (multi-instance), this should be migrated to 
 * Bucket4j-Redis or Bucket4j-Hazelcast using JCache.
 */
@Configuration
public class RateLimitConfig {

    // Default Fallbacks
    @Value("${rate-limit.capacity:100}")
    private long defaultCapacity;

    @Value("${rate-limit.refill-tokens:100}")
    private long defaultRefillTokens;

    @Value("${rate-limit.refill-duration-minutes:1}")
    private long defaultRefillDurationMinutes;

    @Value("${rate-limit.live-param.capacity:100}")
    private long liveParamCapacity;

    @Value("${rate-limit.auth.capacity:3}")
    private long authCapacity = 3;

    @Value("${rate-limit.auth.refill-tokens:3}")
    private long authRefillTokens = 3;

    @Value("${rate-limit.auth.refill-duration-minutes:1}")
    private long authRefillDurationMinutes = 1;

    @Value("${rate-limit.ping.capacity:60}")
    private long pingCapacity;

    @Value("${rate-limit.ping.refill-tokens:60}")
    private long pingRefillTokens;

    @Value("${rate-limit.ping.refill-duration-minutes:1}")
    private long pingRefillDurationMinutes;

    /**
     * Bounded, auto-expiring cache for rate-limit Buckets.
     * 
     * Using Caffeine instead of a raw ConcurrentHashMap prevents the
     * unbounded memory-leak DoS vector (SEC-02 / CWE-770): entries are
     * evicted after 30 minutes of inactivity and the map is capped at
     * 100 000 entries so JVM heap cannot be exhausted by IP rotation.
     */
    @Bean
    public Cache<String, Bucket> rateLimitBuckets() {
        // shortcut: single-node Coolify deployment (1 backend replica), switch rate-limit buckets to Bucket4j-Redis when scaling past 1 replica
        return Caffeine.newBuilder()
                .expireAfterAccess(Duration.ofMinutes(30))
                .maximumSize(100_000)
                .build();
    }

    /**
     * Strict configuration for authentication endpoints.
     * Prevents brute force and credential stuffing.
     * Uses a fraction of the default capacity for higher security.
     */
    public Bucket createAuthBucket() {
        return Bucket.builder()
                .addLimit(Bandwidth.builder()
                        .capacity(Math.max(1, authCapacity))
                        .refillIntervally(Math.max(1, authRefillTokens), Duration.ofMinutes(Math.max(1, authRefillDurationMinutes)))
                        .build())
                .build();
    }

    /**
     * Configuration for expensive AWS Polly operations.
     * Uses dynamic values from environment/application.properties.
     */
    public Bucket createTtsBucket() {
        return Bucket.builder()
                .addLimit(Bandwidth.builder()
                        .capacity(defaultCapacity)
                        .refillIntervally(defaultRefillTokens, Duration.ofMinutes(defaultRefillDurationMinutes))
                        .build())
                .build();
    }

    public Bucket createLiveParamBucket() {
        return Bucket.builder()
                .addLimit(Bandwidth.builder()
                        .capacity(liveParamCapacity)
                        .refillIntervally(liveParamCapacity, Duration.ofMinutes(1))
                        .build())
                .build();
    }

    /**
     * General configuration for public endpoints (like contact forms).
     */
    public Bucket createPublicBucket() {
        return Bucket.builder()
                .addLimit(Bandwidth.builder()
                        .capacity(defaultCapacity)
                        .refillIntervally(defaultRefillTokens, Duration.ofMinutes(defaultRefillDurationMinutes))
                        .build())
                .build();
    }

    /**
     * Rate limit configuration for health check pings.
     * Allows continuous container health checks (e.g. 60 pings/minute),
     * while blocking external flooding.
     */
    public Bucket createPingBucket() {
        return Bucket.builder()
                .addLimit(Bandwidth.builder()
                        .capacity(pingCapacity)
                        .refillIntervally(pingRefillTokens, Duration.ofMinutes(pingRefillDurationMinutes))
                        .build())
                .build();
    }

    /**
     * Configuration for Speech-to-Text operations.
     * Restrictive to prevent cost-exhaustion from large file processing.
     */
    public Bucket createSttBucket() {
        return Bucket.builder()
                .addLimit(Bandwidth.builder()
                        .capacity(5) // Allow small burst of transcriptions
                        .refillIntervally(5, Duration.ofHours(1)) // 5 tokens per hour
                        .build())
                .build();
    }

    public Bucket createOtpVerifyBucket() {
        return Bucket.builder()
                .addLimit(Bandwidth.builder()
                        .capacity(5) // Allow 5 validation attempts
                        .refillIntervally(5, Duration.ofMinutes(1)) // Refill 5 tokens every 1 minute
                        .build())
                .build();
    }

    public Bucket createOtpResendBucket() {
        return Bucket.builder()
                .addLimit(Bandwidth.builder()
                        .capacity(1) // Enforce 60-second cooldown
                        .refillIntervally(1, Duration.ofMinutes(1)) // Refill 1 token every minute
                        .build())
                .build();
    }

    public Bucket createPasswordResetBucket() {
        return Bucket.builder()
                .addLimit(Bandwidth.builder()
                        .capacity(3) // Allow max 3 reset/forgot requests
                        .refillIntervally(3, Duration.ofMinutes(5)) // Refill 3 tokens every 5 minutes
                        .build())
                .build();
    }
}
