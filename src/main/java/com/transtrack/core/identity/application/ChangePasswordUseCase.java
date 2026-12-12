package com.transtrack.core.identity.application;

import com.transtrack.core.identity.domain.User;
import com.transtrack.core.identity.infrastructure.UserRepository;
import com.transtrack.core.shared.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Allows enrolled users whose initial passwords were created by Super Admin to change their password.
 */
@Service
public class ChangePasswordUseCase {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public ChangePasswordUseCase(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public Result execute(UUID userId, String currentPassword, String newPassword) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "ERR-AUTH-USER_NOT_FOUND",
                        "User account not found"
                ));

        if (!user.isActive()) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "ERR-AUTH-ACCOUNT_INACTIVE",
                    "Account is deactivated"
            );
        }

        if (user.getPasswordHash() == null || !passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "ERR-AUTH-INVALID_CREDENTIALS",
                    "Current password is incorrect"
            );
        }

        if (newPassword == null
                || newPassword.length() < 8
                || !newPassword.matches(".*[A-Z].*")
                || !newPassword.matches(".*[a-z].*")
                || !newPassword.matches(".*\\d.*")
                || !newPassword.matches(".*[^A-Za-z0-9].*")) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "ERR-VALIDATION",
                    "Password must be at least 8 characters with uppercase, lowercase, number and special character"
            );
        }

        if (currentPassword.equals(newPassword)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "ERR-VALIDATION",
                    "New password must be different from current password"
            );
        }

        Instant now = Instant.now();
        user.changePassword(passwordEncoder.encode(newPassword), now);
        userRepository.save(user);

        return new Result(true, false, now);
    }

    public record Result(boolean changed, boolean mustChangePassword, Instant passwordChangedAt) {
    }
}
