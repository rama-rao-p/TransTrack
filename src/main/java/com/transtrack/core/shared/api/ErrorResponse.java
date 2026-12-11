package com.transtrack.core.shared.api;

/**
 * Standardized error response envelope used across all REST endpoints.
 */
public record ErrorResponse(
        String code,
        String message,
        String traceId
) {
}
