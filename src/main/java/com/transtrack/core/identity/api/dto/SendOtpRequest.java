package com.transtrack.core.identity.api.dto;

import com.transtrack.core.identity.domain.OtpPurpose;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request payload for {@code POST /api/v1/auth/otp/send}.
 */
public record SendOtpRequest(
        @NotBlank(message = "phone is required")
        @Size(max = 20, message = "phone must not exceed 20 characters")
        @Pattern(regexp = "^\\+?\\d{10,15}$", message = "Invalid Phone Number")
        String phone,

        @NotNull(message = "purpose is required")
        OtpPurpose purpose
) {
}
