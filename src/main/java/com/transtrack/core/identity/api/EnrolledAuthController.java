package com.transtrack.core.identity.api;

import com.transtrack.core.identity.application.ChangePasswordUseCase;
import com.transtrack.core.identity.application.CredentialLoginUseCase;
import com.transtrack.core.identity.domain.Role;
import com.transtrack.core.shared.exception.ApiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Unified Username/Password authentication from the Customer Login page and self-service Change Password endpoint.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class EnrolledAuthController {

    private final CredentialLoginUseCase credentialLoginUseCase;
    private final ChangePasswordUseCase changePasswordUseCase;

    public EnrolledAuthController(
            CredentialLoginUseCase credentialLoginUseCase,
            ChangePasswordUseCase changePasswordUseCase
    ) {
        this.credentialLoginUseCase = credentialLoginUseCase;
        this.changePasswordUseCase = changePasswordUseCase;
    }

    @PostMapping("/login/credentials")
    public ResponseEntity<CredentialLoginResponse> loginWithCredentials(
            @Valid @RequestBody CredentialLoginRequest request
    ) {
        CredentialLoginUseCase.Result res = credentialLoginUseCase.execute(
                request.username(), request.password(), request.totp());
        return ResponseEntity.ok(new CredentialLoginResponse(
                res.userId(),
                res.username(),
                res.fullName(),
                res.roles(),
                res.redirectUrl(),
                res.mustChangePassword(),
                res.partnerApiKey(),
                res.accessToken(),
                res.serverTime()
        ));
    }

    @PostMapping("/password/change")
    public ResponseEntity<ChangePasswordResponse> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            Authentication authentication
    ) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UUID userId)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "ERR-AUTH-UNAUTHORIZED", "Authentication required");
        }
        ChangePasswordUseCase.Result res = changePasswordUseCase.execute(
                userId,
                request.currentPassword(),
                request.newPassword()
        );
        return ResponseEntity.ok(new ChangePasswordResponse(
                res.changed(),
                res.mustChangePassword(),
                res.passwordChangedAt()
        ));
    }

    public record CredentialLoginRequest(
            @NotBlank(message = "Username is required") String username,
            @NotBlank(message = "Password is required") String password,
            String totp
    ) {
    }

    public record CredentialLoginResponse(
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

    public record ChangePasswordRequest(
            @NotBlank(message = "Current password is required") String currentPassword,
            @NotBlank(message = "New password is required") String newPassword
    ) {
    }

    public record ChangePasswordResponse(
            boolean changed,
            boolean mustChangePassword,
            Instant passwordChangedAt
    ) {
    }
}
