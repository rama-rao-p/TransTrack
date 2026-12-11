package com.transtrack.core.identity.application;

import java.time.Duration;
import java.util.Optional;

/**
 * Port for issuing and consuming single-use registration verification tokens after OTP verify.
 */
public interface VerificationTokenStore {

    String issue(String phone, Duration ttl);

    Optional<String> consumePhone(String token);
}
