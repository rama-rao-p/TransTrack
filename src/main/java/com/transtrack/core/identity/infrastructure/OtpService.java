package com.transtrack.core.identity.infrastructure;

import com.transtrack.core.identity.application.OtpChallengeStore;
import com.transtrack.core.identity.domain.OtpPurpose;
import com.transtrack.core.shared.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Generates, hashes (HMAC-SHA256), and verifies short-lived OTP challenges.
 */
@Service
public class OtpService {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final int MAX_VERIFY_ATTEMPTS = 3;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final OtpChallengeStore challengeStore;
    private final OtpProperties properties;

    public OtpService(OtpChallengeStore challengeStore, OtpProperties properties) {
        this.challengeStore = challengeStore;
        this.properties = properties;
    }

    /**
     * Generates a numeric OTP, hashes it with HMAC-SHA256, stores the challenge with TTL, and returns details.
     */
    public GeneratedOtp createAndStoreChallenge(String phone, OtpPurpose purpose) {
        String otp = generateNumericOtp(properties.length());
        UUID challengeId = UUID.randomUUID();
        String otpHash = hmacSha256(challengeId + ":" + phone + ":" + purpose.name() + ":" + otp);

        Duration ttl = Duration.ofMinutes(properties.ttlMinutes());
        Instant now = Instant.now();
        Instant expiresAt = now.plus(ttl);

        challengeStore.save(purpose, phone, challengeId, otpHash, ttl);

        return new GeneratedOtp(challengeId, otp, expiresAt, now);
    }

    /**
     * Verifies a submitted OTP against the stored challenge, enforcing max attempts and single-use consumption.
     */
    public void verifyChallenge(String phone, OtpPurpose purpose, String otp) {
        OtpChallengeStore.StoredChallenge challenge = challengeStore.find(purpose, phone)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.GONE,
                        "ERR-AUTH-OTP_EXPIRED",
                        "OTP has expired or was not requested"
                ));

        if (challenge.attempts() >= MAX_VERIFY_ATTEMPTS) {
            throw new ApiException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "ERR-AUTH-OTP_LOCKED",
                    "Maximum OTP attempts exceeded. Please request a new OTP."
            );
        }

        String expectedHash = challenge.otpHash();
        String candidateHash = hmacSha256(challenge.challengeId() + ":" + phone + ":" + purpose.name() + ":" + otp);

        if (!MessageDigest.isEqual(
                expectedHash.getBytes(StandardCharsets.UTF_8),
                candidateHash.getBytes(StandardCharsets.UTF_8))) {
            int attempts = challengeStore.incrementAttempts(purpose, phone);
            if (attempts >= MAX_VERIFY_ATTEMPTS) {
                throw new ApiException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "ERR-AUTH-OTP_LOCKED",
                        "Maximum OTP attempts exceeded. Please request a new OTP."
                );
            }
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "ERR-AUTH-OTP_INVALID",
                    "Invalid OTP. Please check and try again."
            );
        }

        challengeStore.delete(purpose, phone);
    }

    String hmacSha256(String payload) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            SecretKeySpec keySpec = new SecretKeySpec(
                    properties.hmacSecret().getBytes(StandardCharsets.UTF_8),
                    HMAC_ALGORITHM
            );
            mac.init(keySpec);
            byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException | InvalidKeyException ex) {
            throw new IllegalStateException("Failed to compute OTP HMAC", ex);
        }
    }

    private String generateNumericOtp(int length) {
        int bound = (int) Math.pow(10, length);
        int value = SECURE_RANDOM.nextInt(bound);
        return String.format("%0" + length + "d", value);
    }

    public static String challengeKey(OtpPurpose purpose, String phone) {
        return "otp:challenge:" + purpose.name() + ":" + phone;
    }

    public record GeneratedOtp(UUID challengeId, String otp, Instant expiresAt, Instant serverTime) {
    }
}
