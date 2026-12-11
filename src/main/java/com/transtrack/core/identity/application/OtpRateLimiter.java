package com.transtrack.core.identity.application;

import com.transtrack.core.identity.domain.OtpPurpose;

/**
 * Port for enforcing OTP request rate limits and cooldowns.
 */
public interface OtpRateLimiter {

    void checkAndConsume(String phone, String clientIp, OtpPurpose purpose);
}
