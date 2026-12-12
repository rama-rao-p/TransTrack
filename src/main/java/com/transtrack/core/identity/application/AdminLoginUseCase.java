package com.transtrack.core.identity.application;

import com.transtrack.core.identity.domain.Role;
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
 * Authenticates individual Platform Admins using Email, BCrypt Password, and TOTP MFA.
 */
@Service
public class AdminLoginUseCase {

    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AdminMfaService adminMfaService;
    private final JwtTokenService jwtTokenService;

    public AdminLoginUseCase(
            UserRepository userRepository,
            UserRoleRepository userRoleRepository,
            PasswordEncoder passwordEncoder,
            AdminMfaService adminMfaService,
            JwtTokenService jwtTokenService
    ) {
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminMfaService = adminMfaService;
        this.jwtTokenService = jwtTokenService;
    }

    @Transactional(readOnly = true)
    public Result execute(String rawEmail, String rawPassword, String rawTotp) {
        String email = rawEmail.trim();
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "ERR-AUTH-INVALID_CREDENTIALS",
                        "Invalid email or password"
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
        boolean hasAdminRole = roles.stream().anyMatch(Role::isAdmin);
        if (!hasAdminRole) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "ERR-AUTH-ROLE_NOT_ALLOWED",
                    "Admin privileges required"
            );
        }

        if (user.getPasswordHash() == null || !passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "ERR-AUTH-INVALID_CREDENTIALS",
                    "Invalid email or password"
            );
        }

        if (!user.isMfaEnabled() || !adminMfaService.verifyCode(user.getId(), user.getTotpSecret(), rawTotp.trim())) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "ERR-AUTH-OTP_INVALID",
                    "Invalid TOTP code"
            );
        }

        String accessToken = jwtTokenService.generateAccessToken(user.getId(), user.getPhone(), roles);
        return new Result(user.getId(), user.getEmail(), user.getFullName(), roles,
                user.isMustChangePassword(), accessToken, Instant.now());
    }

    public record Result(
            UUID userId,
            String email,
            String fullName,
            List<Role> roles,
            boolean mustChangePassword,
            String accessToken,
            Instant serverTime
    ) {
    }
}
