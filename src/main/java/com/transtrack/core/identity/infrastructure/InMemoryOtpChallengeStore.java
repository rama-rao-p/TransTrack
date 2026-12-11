package com.transtrack.core.identity.infrastructure;

import com.transtrack.core.identity.application.OtpChallengeStore;
import com.transtrack.core.identity.domain.OtpPurpose;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory {@link OtpChallengeStore} for standalone {@code local} profile without Redis.
 */
@Component
@Profile("local")
public class InMemoryOtpChallengeStore implements OtpChallengeStore {

    private final Map<String, Entry> challenges = new ConcurrentHashMap<>();

    @Override
    public void save(OtpPurpose purpose, String phone, UUID challengeId, String otpHash, Duration ttl) {
        challenges.put(key(purpose, phone), new Entry(challengeId, otpHash, 0, Instant.now().plus(ttl)));
    }

    @Override
    public Optional<StoredChallenge> find(OtpPurpose purpose, String phone) {
        String key = key(purpose, phone);
        Entry entry = challenges.get(key);
        if (entry == null || !entry.expiresAt().isAfter(Instant.now())) {
            challenges.remove(key);
            return Optional.empty();
        }
        return Optional.of(new StoredChallenge(entry.challengeId(), entry.otpHash(), entry.attempts()));
    }

    @Override
    public int incrementAttempts(OtpPurpose purpose, String phone) {
        String key = key(purpose, phone);
        Entry updated = challenges.computeIfPresent(key, (k, existing) ->
                new Entry(existing.challengeId(), existing.otpHash(), existing.attempts() + 1, existing.expiresAt()));
        return updated != null ? updated.attempts() : 1;
    }

    @Override
    public void delete(OtpPurpose purpose, String phone) {
        challenges.remove(key(purpose, phone));
    }

    private String key(OtpPurpose purpose, String phone) {
        return "otp:challenge:" + purpose.name() + ":" + phone;
    }

    private record Entry(UUID challengeId, String otpHash, int attempts, Instant expiresAt) {
    }
}
