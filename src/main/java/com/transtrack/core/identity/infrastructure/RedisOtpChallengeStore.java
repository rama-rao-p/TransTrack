package com.transtrack.core.identity.infrastructure;

import com.transtrack.core.identity.application.OtpChallengeStore;
import com.transtrack.core.identity.domain.OtpPurpose;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Redis-backed {@link OtpChallengeStore} storing hashed OTP challenges with TTL.
 */
@Component
@Profile("!local")
public class RedisOtpChallengeStore implements OtpChallengeStore {

    private final StringRedisTemplate redisTemplate;

    public RedisOtpChallengeStore(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public void save(OtpPurpose purpose, String phone, UUID challengeId, String otpHash, Duration ttl) {
        String key = key(purpose, phone);
        redisTemplate.opsForHash().putAll(key, Map.of(
                "challengeId", challengeId.toString(),
                "otpHash", otpHash,
                "attempts", "0"
        ));
        redisTemplate.expire(key, ttl);
    }

    @Override
    public Optional<StoredChallenge> find(OtpPurpose purpose, String phone) {
        Map<Object, Object> entries = redisTemplate.opsForHash().entries(key(purpose, phone));
        if (entries.isEmpty()) {
            return Optional.empty();
        }
        UUID challengeId = UUID.fromString(String.valueOf(entries.get("challengeId")));
        String otpHash = String.valueOf(entries.get("otpHash"));
        int attempts = Integer.parseInt(String.valueOf(entries.getOrDefault("attempts", "0")));
        return Optional.of(new StoredChallenge(challengeId, otpHash, attempts));
    }

    @Override
    public int incrementAttempts(OtpPurpose purpose, String phone) {
        Long updated = redisTemplate.opsForHash().increment(key(purpose, phone), "attempts", 1L);
        return updated != null ? updated.intValue() : 1;
    }

    @Override
    public void delete(OtpPurpose purpose, String phone) {
        redisTemplate.delete(key(purpose, phone));
    }

    private String key(OtpPurpose purpose, String phone) {
        return "otp:challenge:" + purpose.name() + ":" + phone;
    }
}
