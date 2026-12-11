package com.transtrack.core.identity.api.dto;

import com.transtrack.core.identity.domain.Role;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Response payload for {@code POST /api/v1/auth/otp/verify}.
 */
public record VerifyOtpResponse(
        boolean verified,
        boolean registrationRequired,
        String tempToken,
        String accessToken,
        UUID userId,
        String fullName,
        List<Role> roles,
        Instant serverTime
) {
}
