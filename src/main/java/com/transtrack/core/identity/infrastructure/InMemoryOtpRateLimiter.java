package com.transtrack.core.identity.infrastructure;

import com.transtrack.core.identity.application.OtpRateLimiter;
import com.transtrack.core.identity.domain.OtpPurpose;
import com.transtrack.core.shared.exception.ApiException;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory {@link OtpRateLimiter} for standalone {@code local} profile without Redis.
 */
@Component
@Profile("local")
public class InMemoryOtpRateLimiter implements OtpRateLimiter {

    private final OtpProperties properties;
    private final Map<String, Instant> cooldowns = new ConcurrentHashMap<>();
    private final Map<String, WindowCounter> counters = new ConcurrentHashMap<>();

    public InMemoryOtpRateLimiter(OtpProperties properties) {
        this.properties = properties;
    }

    @Override
    public void checkAndConsume(String phone, String clientIp, OtpPurpose purpose) {
        Instant now = Instant.now();
        if (properties.cooldownSeconds() > 0) {
            String cooldownKey = purpose.name() + ":" + phone;
            Instant existing = cooldowns.get(cooldownKey);
            if (existing != null && existing.isAfter(now)) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "ERR-AUTH-OTP_LOCKED",
                        "Please wait before requesting another OTP.");
            }
            cooldowns.put(cooldownKey, now.plusSeconds(properties.cooldownSeconds()));
        }

        enforceWindow("phone:" + phone, properties.maxPerWindow(), now);
        if (clientIp != null && !clientIp.isBlank()) {
            enforceWindow("ip:" + clientIp, properties.maxPerWindow() * 4L, now);
        }
    }

    private void enforceWindow(String key, long maxAllowed, Instant now) {
        long windowSeconds = properties.rateLimitWindowMinutes() * 60L;
        WindowCounter updated = counters.compute(key, (k, existing) -> {
            if (existing == null || !existing.expiresAt().isAfter(now)) {
                return new WindowCounter(1L, now.plusSeconds(windowSeconds));
            }
            return new WindowCounter(existing.count() + 1L, existing.expiresAt());
        });
        if (updated.count() > maxAllowed) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "ERR-AUTH-OTP_LOCKED",
                    "Too many OTP requests. Please try again later.");
        }
    }

    private record WindowCounter(long count, Instant expiresAt) {
    }
}
