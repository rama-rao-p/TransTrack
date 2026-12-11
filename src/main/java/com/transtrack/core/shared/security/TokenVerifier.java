package com.transtrack.core.shared.security;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Verifies bearer JWT tokens and extracts principal identity and role names.
 */
public interface TokenVerifier {

    Optional<AuthenticatedPrincipal> verify(String token);

    record AuthenticatedPrincipal(UUID userId, List<String> roles) {
    }
}
