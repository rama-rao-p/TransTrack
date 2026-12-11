package com.transtrack.core.identity.infrastructure;

import com.transtrack.core.identity.domain.OtpPurpose;
import com.transtrack.core.shared.exception.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.HttpStatus;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RedisOtpRateLimiterTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private RedisOtpRateLimiter rateLimiter;

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        OtpProperties properties = new OtpProperties(6, 5, 5, 60, 60, "test-secret");
        rateLimiter = new RedisOtpRateLimiter(redisTemplate, properties);
    }

    @Test
    void allowsRequestWithinLimitsAndSetsTtlOnFirstHit() {
        when(valueOperations.setIfAbsent("otp:cooldown:LOGIN:+919876543210", "1", Duration.ofSeconds(60)))
                .thenReturn(true);
        when(valueOperations.increment("otp:rate:phone:+919876543210")).thenReturn(1L);
        when(valueOperations.increment("otp:rate:ip:127.0.0.1")).thenReturn(1L);

        rateLimiter.checkAndConsume("+919876543210", "127.0.0.1", OtpPurpose.LOGIN);

        verify(redisTemplate).expire("otp:rate:phone:+919876543210", Duration.ofMinutes(60));
        verify(redisTemplate).expire("otp:rate:ip:127.0.0.1", Duration.ofMinutes(60));
    }

    @Test
    void rejectsWhenCooldownIsActive() {
        when(valueOperations.setIfAbsent("otp:cooldown:REGISTER:+919876543210", "1", Duration.ofSeconds(60)))
                .thenReturn(false);

        assertThatThrownBy(() -> rateLimiter.checkAndConsume("+919876543210", "127.0.0.1", OtpPurpose.REGISTER))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    org.assertj.core.api.Assertions.assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                    org.assertj.core.api.Assertions.assertThat(apiEx.getCode()).isEqualTo("ERR-AUTH-OTP_LOCKED");
                });
    }

    @Test
    void rejectsWhenPhoneWindowLimitExceeded() {
        when(valueOperations.setIfAbsent("otp:cooldown:LOGIN:+919876543210", "1", Duration.ofSeconds(60)))
                .thenReturn(true);
        when(valueOperations.increment("otp:rate:phone:+919876543210")).thenReturn(6L);

        assertThatThrownBy(() -> rateLimiter.checkAndConsume("+919876543210", "127.0.0.1", OtpPurpose.LOGIN))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    org.assertj.core.api.Assertions.assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                    org.assertj.core.api.Assertions.assertThat(apiEx.getCode()).isEqualTo("ERR-AUTH-OTP_LOCKED");
                });
    }
}
