package com.transtrack.core.identity.infrastructure;

import com.transtrack.core.identity.application.VerificationTokenStore;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory {@link VerificationTokenStore} for standalone {@code local} profile without Redis.
 */
@Component
@Profile("local")
public class InMemoryVerificationTokenStore implements VerificationTokenStore {

    private final Map<String, Entry> tokens = new ConcurrentHashMap<>();

    @Override
    public String issue(String phone, Duration ttl) {
        String token = UUID.randomUUID().toString();
        tokens.put(token, new Entry(phone, Instant.now().plus(ttl)));
        return token;
    }

    @Override
    public Optional<String> consumePhone(String token) {
        Entry entry = tokens.remove(token);
        if (entry == null || !entry.expiresAt().isAfter(Instant.now())) {
            return Optional.empty();
        }
        return Optional.of(entry.phone());
    }

    private record Entry(String phone, Instant expiresAt) {
    }
}
