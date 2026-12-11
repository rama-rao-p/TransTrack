package com.transtrack.core.identity.application;

import com.transtrack.core.identity.domain.OtpPurpose;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/**
 * Port for storing, reading, and consuming short-lived hashed OTP challenges.
 */
public interface OtpChallengeStore {

    void save(OtpPurpose purpose, String phone, UUID challengeId, String otpHash, Duration ttl);

    Optional<StoredChallenge> find(OtpPurpose purpose, String phone);

    int incrementAttempts(OtpPurpose purpose, String phone);

    void delete(OtpPurpose purpose, String phone);

    record StoredChallenge(UUID challengeId, String otpHash, int attempts) {
    }
}
