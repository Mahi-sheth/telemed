package com.mediconnect.telemed.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class RateLimiterService {

    private static final Logger log = LoggerFactory.getLogger(RateLimiterService.class);
    public static final int PATIENT_LIMIT = 100;
    public static final int DOCTOR_LIMIT = 10_000;
    public static final int IP_LIMIT = 1_000;
    public static final int WINDOW_SECONDS = 3600;

    private final RedisTemplate<String, Object> redisTemplate;
    private final Map<String, AtomicInteger> localCounters = new ConcurrentHashMap<>();

    public RateLimiterService(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public boolean checkRateLimit(String type, String id, int limit) {
        String key = "rate_limit:" + type + ":" + id;
        try {
            Long count = redisTemplate.opsForValue().increment(key);
            if (count != null && count == 1L) {
                redisTemplate.expire(key, Duration.ofSeconds(WINDOW_SECONDS));
            }
            boolean allowed = count != null && count <= limit;
            if (!allowed) {
                log.warn("Rate limit exceeded for {}", key);
            }
            return allowed;
        } catch (Exception ex) {
            log.error("Redis is down for rate limiting. Using in-memory fallback for {}", key, ex);
            int count = localCounters.computeIfAbsent(key, k -> new AtomicInteger(0)).incrementAndGet();
            return count <= limit;
        }
    }

    public void incrementCounter(String type, String id) {
        checkRateLimit(type, id, Integer.MAX_VALUE);
    }
}
