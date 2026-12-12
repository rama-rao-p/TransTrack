package com.transtrack.core.identity.application;

import com.transtrack.core.identity.domain.Role;
import com.transtrack.core.identity.domain.RolePortalResolver;
import com.transtrack.core.identity.domain.User;
import com.transtrack.core.identity.domain.UserRole;
import com.transtrack.core.identity.infrastructure.AdminMfaService;
import com.transtrack.core.identity.infrastructure.JwtTokenService;
import com.transtrack.core.identity.infrastructure.UserRepository;
import com.transtrack.core.identity.infrastructure.UserRoleRepository;
import com.transtrack.core.shared.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Authenticates Super-Admin-enrolled users from the Customer Login page using Username (or Email/Phone) and Password,
 * returning their deterministic role-specific HTML page URL without delay.
 */
@Service
public class CredentialLoginUseCase {

    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final AdminMfaService adminMfaService;

    public CredentialLoginUseCase(
            UserRepository userRepository,
            UserRoleRepository userRoleRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenService jwtTokenService,
            AdminMfaService adminMfaService
    ) {
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
        this.adminMfaService = adminMfaService;
    }

    @Transactional(readOnly = true)
    public Result execute(String rawUsername, String rawPassword, String rawTotp) {
        String identifier = rawUsername.trim();
        User user = userRepository.findByUsernameIgnoreCase(identifier)
                .or(() -> userRepository.findByEmailIgnoreCase(identifier))
                .or(() -> userRepository.findByPhone(identifier))
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "ERR-AUTH-INVALID_CREDENTIALS",
                        "Invalid username or password"
                ));

        if (!user.isActive()) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "ERR-AUTH-ACCOUNT_INACTIVE",
                    "Account is deactivated"
            );
        }

        if (user.getPasswordHash() == null || !passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "ERR-AUTH-INVALID_CREDENTIALS",
                    "Invalid username or password"
            );
        }

        if (user.isMfaEnabled()) {
            if (rawTotp == null || rawTotp.isBlank()) {
                throw new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "ERR-AUTH-MFA_REQUIRED",
                        "Authenticator code required"
                );
            }
            if (!adminMfaService.verifyCode(user.getId(), user.getTotpSecret(), rawTotp.trim())) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "ERR-AUTH-OTP_INVALID",
                        "Invalid TOTP"
                );
            }
        }

        List<Role> roles = userRoleRepository.findByUserId(user.getId()).stream()
                .map(UserRole::getRole)
                .toList();
        String redirectUrl = RolePortalResolver.resolveRedirectUrl(roles);
        String accessToken = jwtTokenService.generateAccessToken(user.getId(), user.getPhone(), roles);

        return new Result(
                user.getId(),
                user.getUsername() != null ? user.getUsername() : user.getPhone(),
                user.getFullName(),
                roles,
                redirectUrl,
                user.isMustChangePassword(),
                user.getPartnerApiKey(),
                accessToken,
                Instant.now()
        );
    }

    public record Result(
            UUID userId,
            String username,
            String fullName,
            List<Role> roles,
            String redirectUrl,
            boolean mustChangePassword,
            String partnerApiKey,
            String accessToken,
            Instant serverTime
    ) {
    }
}
