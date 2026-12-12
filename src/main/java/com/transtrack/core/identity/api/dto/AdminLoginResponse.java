package com.transtrack.core.identity.api.dto;

import com.transtrack.core.identity.domain.Role;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Response payload for {@code POST /api/v1/auth/admin/login}.
 */
public record AdminLoginResponse(
        UUID userId,
        String email,
        String fullName,
        List<Role> roles,
        boolean mustChangePassword,
        String accessToken,
        Instant serverTime
) {
}
