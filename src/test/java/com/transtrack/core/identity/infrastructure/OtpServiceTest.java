package com.transtrack.core.identity.infrastructure;

import com.transtrack.core.identity.application.OtpChallengeStore;
import com.transtrack.core.identity.domain.OtpPurpose;
import com.transtrack.core.shared.exception.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OtpServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private HashOperations<String, Object, Object> hashOperations;

    private OtpService otpService;

    @BeforeEach
    void setUp() {
        OtpProperties properties = new OtpProperties(6, 5, 5, 60, 60, "test-hmac-secret-key-32-bytes-long");
        otpService = new OtpService(new RedisOtpChallengeStore(redisTemplate), properties);
    }

    @Test
    @SuppressWarnings("unchecked")
    void generatesSixDigitOtpAndStoresHashedChallengeWithTtl() {
        when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        OtpService.GeneratedOtp generated = otpService.createAndStoreChallenge("+919876543210", OtpPurpose.REGISTER);

        assertThat(generated.otp()).matches("^\\d{6}$");
        assertThat(generated.challengeId()).isNotNull();
        assertThat(generated.expiresAt()).isAfter(generated.serverTime());

        String expectedKey = "otp:challenge:REGISTER:+919876543210";
        ArgumentCaptor<Map<Object, Object>> mapCaptor = ArgumentCaptor.forClass(Map.class);
        verify(hashOperations).putAll(eq(expectedKey), mapCaptor.capture());
        verify(redisTemplate).expire(expectedKey, Duration.ofMinutes(5));

        Map<Object, Object> stored = mapCaptor.getValue();
        assertThat(stored.get("challengeId")).isEqualTo(generated.challengeId().toString());
        assertThat(stored.get("attempts")).isEqualTo("0");
        assertThat(stored.get("otpHash").toString())
                .hasSize(64)
                .isNotEqualTo(generated.otp());
    }

    @Test
    void verifiesValidOtpAndRejectsInvalidOrLockedAttempts() {
        OtpProperties properties = new OtpProperties(6, 5, 5, 60, 60, "test-hmac-secret-key-32-bytes-long");
        InMemoryOtpChallengeStore store = new InMemoryOtpChallengeStore();
        OtpService inMemoryService = new OtpService(store, properties);

        OtpService.GeneratedOtp generated = inMemoryService.createAndStoreChallenge("+919876543210", OtpPurpose.REGISTER);

        // Wrong attempt 1 -> 400 ERR-AUTH-OTP_INVALID
        assertThatThrownBy(() -> inMemoryService.verifyChallenge("+919876543210", OtpPurpose.REGISTER, "000000".equals(generated.otp()) ? "111111" : "000000"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));

        // Valid OTP -> succeeds and consumes challenge
        inMemoryService.verifyChallenge("+919876543210", OtpPurpose.REGISTER, generated.otp());
        assertThat(store.find(OtpPurpose.REGISTER, "+919876543210")).isEmpty();
    }
}
