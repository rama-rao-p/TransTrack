package com.transtrack.core.identity.infrastructure;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for OTP generation, TTL, and rate limiting.
 */
@ConfigurationProperties(prefix = "transtrack.otp")
public record OtpProperties(
        int length,
        long ttlMinutes,
        long maxPerWindow,
        long rateLimitWindowMinutes,
        long cooldownSeconds,
        String hmacSecret
) {
    public OtpProperties {
        if (length <= 0) {
            length = 6;
        }
        if (ttlMinutes <= 0) {
            ttlMinutes = 5;
        }
        if (maxPerWindow <= 0) {
            maxPerWindow = 5;
        }
        if (rateLimitWindowMinutes <= 0) {
            rateLimitWindowMinutes = 60;
        }
        if (cooldownSeconds < 0) {
            cooldownSeconds = 60;
        }
    }
}
