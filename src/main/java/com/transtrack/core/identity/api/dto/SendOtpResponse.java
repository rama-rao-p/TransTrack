package com.transtrack.core.identity.api.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Response payload for {@code POST /api/v1/auth/otp/send}.
 */
public record SendOtpResponse(
        UUID challengeId,
        Instant expiresAt,
        Instant serverTime
) {
}
