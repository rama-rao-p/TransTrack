package com.transtrack.core.identity.application;

import com.transtrack.core.identity.domain.OtpPurpose;
import com.transtrack.core.identity.domain.Role;
import com.transtrack.core.identity.domain.User;
import com.transtrack.core.identity.domain.UserRole;
import com.transtrack.core.identity.infrastructure.JwtTokenService;
import com.transtrack.core.identity.infrastructure.OtpService;
import com.transtrack.core.identity.infrastructure.UserRepository;
import com.transtrack.core.identity.infrastructure.UserRoleRepository;
import com.transtrack.core.shared.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Verifies a 6-digit OTP and either issues a registration token or signs in an existing user.
 */
@Service
public class VerifyOtpUseCase {

    private static final Duration TEMP_TOKEN_TTL = Duration.ofMinutes(15);

    private final OtpService otpService;
    private final VerificationTokenStore verificationTokenStore;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final JwtTokenService jwtTokenService;

    public VerifyOtpUseCase(
            OtpService otpService,
            VerificationTokenStore verificationTokenStore,
            UserRepository userRepository,
            UserRoleRepository userRoleRepository,
            JwtTokenService jwtTokenService
    ) {
        this.otpService = otpService;
        this.verificationTokenStore = verificationTokenStore;
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.jwtTokenService = jwtTokenService;
    }

    @Transactional(readOnly = true)
    public Result execute(String rawPhone, OtpPurpose purpose, String otp) {
        String phone = rawPhone.trim();
        otpService.verifyChallenge(phone, purpose, otp.trim());

        Instant now = Instant.now();
        if (purpose == OtpPurpose.REGISTER) {
            if (userRepository.findByPhone(phone).isPresent()) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "ERR-AUTH-PHONE_EXISTS",
                        "An account with this phone number already exists"
                );
            }
            String tempToken = verificationTokenStore.issue(phone, TEMP_TOKEN_TTL);
            return new Result(true, true, tempToken, null, null, null, List.of(), now);
        }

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

        List<Role> roles = userRoleRepository.findByUserId(user.getId()).stream()
                .map(UserRole::getRole)
                .toList();
        String accessToken = jwtTokenService.generateAccessToken(user.getId(), user.getPhone(), roles);
        return new Result(true, false, null, accessToken, user.getId(), user.getFullName(), roles, now);
    }

    public record Result(
            boolean verified,
            boolean registrationRequired,
            String tempToken,
            String accessToken,
            UUID userId,
            String fullName,
            List<Role> roles,
            Instant serverTime
    ) {
    }
}
