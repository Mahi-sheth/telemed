package com.mediconnect.telemed.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mediconnect.telemed.dto.PaymentResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class IdempotencyService {

    private static final Logger log = LoggerFactory.getLogger(IdempotencyService.class);
    private static final String KEY_PREFIX = "idempotency:";
    private static final Duration DEFAULT_TTL = Duration.ofHours(24);

    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;

    public IdempotencyService(RedisTemplate<String, Object> redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    // Step 1: look up a prior payment response in Redis
    public PaymentResponse getFromCache(String idempotencyKey) {
        try {
            Object cached = redisTemplate.opsForValue().get(KEY_PREFIX + idempotencyKey);
            if (cached == null) {
                return null;
            }
            return objectMapper.convertValue(cached, PaymentResponse.class);
        } catch (Exception ex) {
            log.error("Redis is unavailable while reading idempotency key {}. Falling back to database.", idempotencyKey, ex);
            return null;
        }
    }

    // Step 2: store the successful payment response for 24 hours
    public void saveToCache(String idempotencyKey, PaymentResponse paymentResponse, Duration ttl) {
        try {
            Duration expiry = ttl != null ? ttl : DEFAULT_TTL;
            redisTemplate.opsForValue().set(KEY_PREFIX + idempotencyKey, paymentResponse, expiry);
        } catch (Exception ex) {
            log.error("Redis is unavailable while saving idempotency key {}. Database record remains the source of truth.", idempotencyKey, ex);
        }
    }

    public void saveToCache(String idempotencyKey, PaymentResponse paymentResponse) {
        saveToCache(idempotencyKey, paymentResponse, DEFAULT_TTL);
    }

    public void evictFromCache(String idempotencyKey) {
        try {
            redisTemplate.delete(KEY_PREFIX + idempotencyKey);
        } catch (Exception ex) {
            log.error("Redis is unavailable while evicting idempotency key {}", idempotencyKey, ex);
        }
    }
}
