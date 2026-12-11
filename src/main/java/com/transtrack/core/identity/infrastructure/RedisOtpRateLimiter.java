package com.transtrack.core.identity.infrastructure;

import com.transtrack.core.identity.application.OtpRateLimiter;
import com.transtrack.core.identity.domain.OtpPurpose;
import com.transtrack.core.shared.exception.ApiException;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Enforces cooldown and sliding-window OTP request limits per phone and client IP in Redis.
 */
@Component
@Profile("!local")
public class RedisOtpRateLimiter implements OtpRateLimiter {

    private static final long IP_MULTIPLIER = 4L;

    private final StringRedisTemplate redisTemplate;
    private final OtpProperties properties;

    public RedisOtpRateLimiter(StringRedisTemplate redisTemplate, OtpProperties properties) {
        this.redisTemplate = redisTemplate;
        this.properties = properties;
    }

    /**
     * Checks cooldown and window limits for the given phone and IP, incrementing counters if allowed.
     */
    public void checkAndConsume(String phone, String clientIp, OtpPurpose purpose) {
        if (properties.cooldownSeconds() > 0) {
            String cooldownKey = "otp:cooldown:" + purpose.name() + ":" + phone;
            Boolean acquired = redisTemplate.opsForValue()
                    .setIfAbsent(cooldownKey, "1", Duration.ofSeconds(properties.cooldownSeconds()));
            if (Boolean.FALSE.equals(acquired)) {
                throw rateLimitExceeded("Please wait before requesting another OTP.");
            }
        }

        Duration window = Duration.ofMinutes(properties.rateLimitWindowMinutes());
        enforceCounterLimit("otp:rate:phone:" + phone, properties.maxPerWindow(), window);

        if (clientIp != null && !clientIp.isBlank()) {
            long maxPerIp = properties.maxPerWindow() * IP_MULTIPLIER;
            enforceCounterLimit("otp:rate:ip:" + clientIp, maxPerIp, window);
        }
    }

    private void enforceCounterLimit(String key, long maxAllowed, Duration window) {
        Long count = redisTemplate.opsForValue().increment(key);
        if (count != null && count == 1L) {
            redisTemplate.expire(key, window);
        }
        if (count != null && count > maxAllowed) {
            throw rateLimitExceeded("Too many OTP requests. Please try again later.");
        }
    }

    private ApiException rateLimitExceeded(String message) {
        return new ApiException(HttpStatus.TOO_MANY_REQUESTS, "ERR-AUTH-OTP_LOCKED", message);
    }
}
