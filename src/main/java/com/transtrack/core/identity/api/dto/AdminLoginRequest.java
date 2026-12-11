package com.transtrack.core.identity.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Request payload for {@code POST /api/v1/auth/admin/login}.
 */
public record AdminLoginRequest(
        @NotBlank(message = "email is required")
        @Email(message = "email must be valid")
        String email,

        @NotBlank(message = "password is required")
        String password,

        @NotBlank(message = "totp is required")
        @Pattern(regexp = "^\\d{6}$", message = "totp must be 6 digits")
        String totp
) {
}
