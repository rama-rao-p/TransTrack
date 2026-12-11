package com.transtrack.core.identity.api.dto;

import com.transtrack.core.identity.domain.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request payload for {@code POST /api/v1/auth/register}.
 */
public record RegisterRequest(
        @NotBlank(message = "tempToken is required")
        String tempToken,

        @NotBlank(message = "firstName is required")
        @Size(max = 60, message = "firstName must not exceed 60 characters")
        String firstName,

        @NotBlank(message = "lastName is required")
        @Size(max = 60, message = "lastName must not exceed 60 characters")
        String lastName,

        @NotBlank(message = "pinCode is required")
        @Pattern(regexp = "^[A-Za-z0-9\\- ]{4,12}$", message = "pinCode must be 4-12 alphanumeric characters")
        String pinCode,

        @NotBlank(message = "addressLine1 is required")
        @Size(max = 200, message = "addressLine1 must not exceed 200 characters")
        String addressLine1,

        @Size(max = 200, message = "addressLine2 must not exceed 200 characters")
        String addressLine2,

        @NotBlank(message = "city is required")
        @Size(max = 100, message = "city must not exceed 100 characters")
        String city,

        @NotBlank(message = "state is required")
        @Size(max = 100, message = "state must not exceed 100 characters")
        String state,

        @NotBlank(message = "country is required")
        @Size(max = 100, message = "country must not exceed 100 characters")
        String country,

        Double latitude,

        Double longitude,

        @Email(message = "email must be valid")
        @Size(max = 255, message = "email must not exceed 255 characters")
        String email,

        Role role
) {
}
