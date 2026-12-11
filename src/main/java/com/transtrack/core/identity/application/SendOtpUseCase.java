package com.transtrack.core.identity.application;

import com.transtrack.core.identity.domain.OtpPurpose;
import com.transtrack.core.identity.domain.User;
import com.transtrack.core.identity.infrastructure.OtpService;
import com.transtrack.core.identity.infrastructure.UserRepository;
import com.transtrack.core.shared.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Orchestrates phone-first OTP generation, rate limiting, and notification dispatch (US-M01-01).
 */
@Service
public class SendOtpUseCase {

    private final UserRepository userRepository;
    private final OtpRateLimiter rateLimiter;
    private final OtpService otpService;
    private final OtpNotificationSender notificationSender;

    public SendOtpUseCase(
            UserRepository userRepository,
            OtpRateLimiter rateLimiter,
            OtpService otpService,
            OtpNotificationSender notificationSender
    ) {
        this.userRepository = userRepository;
        this.rateLimiter = rateLimiter;
        this.otpService = otpService;
        this.notificationSender = notificationSender;
    }

    @Transactional(readOnly = true)
    public Result execute(String rawPhone, OtpPurpose purpose, String clientIp) {
        String phone = rawPhone.trim();

        // Rate-limit first to prevent phone enumeration and abuse.
        rateLimiter.checkAndConsume(phone, clientIp, purpose);

        if (purpose == OtpPurpose.LOGIN) {
            User user = userRepository.findByPhone(phone)
                    .orElseThrow(() -> new ApiException(
                            HttpStatus.NOT_FOUND,
                            "ERR-AUTH-USER_NOT_FOUND",
                            "No account found for this phone number"
                    ));
            if (!user.isActive()) {
                throw new ApiException(
                        HttpStatus.FORBIDDEN,
                        "ERR-AUTH-ACCOUNT_INACTIVE",
                        "Account is deactivated"
                );
            }
        }

        OtpService.GeneratedOtp generated = otpService.createAndStoreChallenge(phone, purpose);
        notificationSender.sendOtp(phone, generated.otp(), purpose);

        return new Result(generated.challengeId(), generated.expiresAt(), generated.serverTime());
    }

    public record Result(UUID challengeId, Instant expiresAt, Instant serverTime) {
    }
}
