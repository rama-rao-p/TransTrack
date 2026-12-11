package com.transtrack.core.identity.api.dto;

import com.transtrack.core.identity.domain.Role;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Response payload for {@code POST /api/v1/auth/register}.
 */
public record AuthResponse(
        UUID userId,
        String phone,
        String fullName,
        String pinCode,
        String addressLine1,
        String addressLine2,
        String city,
        String state,
        String country,
        List<Role> roles,
        String accessToken,
        Instant serverTime
) {
}
