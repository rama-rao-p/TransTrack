package com.transtrack.core.identity.infrastructure;

import com.transtrack.core.identity.application.VerificationTokenStore;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/**
 * Redis-backed {@link VerificationTokenStore} for single-use registration temp tokens.
 */
@Component
@Profile("!local")
public class RedisVerificationTokenStore implements VerificationTokenStore {

    private final StringRedisTemplate redisTemplate;

    public RedisVerificationTokenStore(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public String issue(String phone, Duration ttl) {
        String token = UUID.randomUUID().toString();
        redisTemplate.opsForValue().set(key(token), phone, ttl);
        return token;
    }

    @Override
    public Optional<String> consumePhone(String token) {
        String phone = redisTemplate.opsForValue().getAndDelete(key(token));
        return Optional.ofNullable(phone);
    }

    private String key(String token) {
        return "otp:verified:" + token;
    }
}
