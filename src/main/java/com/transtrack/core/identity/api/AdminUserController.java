package com.transtrack.core.identity.api;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.transtrack.core.identity.domain.Role;
import com.transtrack.core.identity.domain.RolePortalResolver;
import com.transtrack.core.identity.domain.User;
import com.transtrack.core.identity.domain.UserRole;
import com.transtrack.core.identity.infrastructure.AdminMfaService;
import com.transtrack.core.identity.infrastructure.UserRepository;
import com.transtrack.core.identity.infrastructure.UserRoleRepository;
import com.transtrack.core.shared.exception.ApiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Admin endpoints for listing users, provisioning roles (Admins, Owners, Drivers, B2B, Partners), and toggling status.
 */
@RestController
@RequestMapping("/api/v1/admin/users")
public class AdminUserController {

    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AdminMfaService adminMfaService;

    public AdminUserController(
            UserRepository userRepository,
            UserRoleRepository userRoleRepository,
            PasswordEncoder passwordEncoder,
            AdminMfaService adminMfaService
    ) {
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminMfaService = adminMfaService;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<UserSummary> listUsers() {
        return userRepository.findAll().stream()
                .map(user -> {
                    List<Role> roles = userRoleRepository.findByUserId(user.getId()).stream()
                            .map(UserRole::getRole)
                            .toList();
                    return new UserSummary(
                            user.getId(),
                            user.getUsername(),
                            user.getFullName(),
                            user.getPhone(),
                            user.isActive(),
                            user.isMfaEnabled(),
                            user.isMustChangePassword(),
                            roles,
                            user.getCreatedAt()
                    );
                })
                .toList();
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN_SUPER')")
    @Transactional
    public ResponseEntity<CreateUserResponse> createUser(
            @Valid @RequestBody CreateUserRequest request
    ) {
        if (request.role() == Role.OWNER || request.role() == Role.DRIVER || request.role() == Role.CUSTOMER) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ERR-AUTH-ROLE_NOT_ALLOWED",
                    "ADMIN_SUPER only provisions Admin staff, B2B Admins, and Partner API accounts. ADMIN_OPS onboards Owners.");
        }

        String phone = request.phone().trim();
        if (userRepository.findByPhone(phone).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "ERR-AUTH-PHONE_EXISTS",
                    "A user with this phone number already exists");
        }

        String rawUsername = request.username() != null && !request.username().isBlank()
                ? request.username().trim().toLowerCase()
                : request.fullName().trim().toLowerCase().replaceAll("[^a-z0-9]", "") + "_" + phone.substring(phone.length() - 4);
        if (userRepository.findByUsernameIgnoreCase(rawUsername).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "ERR-AUTH-USERNAME_EXISTS",
                    "A user with this username already exists");
        }

        String email = request.email() != null && !request.email().isBlank() ? request.email().trim() : null;
        if (email != null && userRepository.findByEmailIgnoreCase(email).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "ERR-AUTH-EMAIL_EXISTS",
                    "A user with this email already exists");
        }

        if (request.password() == null || request.password().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ERR-VALIDATION",
                    "Initial password is required for Super-Admin-enrolled accounts");
        }
        if (request.role().isAdmin() && email == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ERR-VALIDATION",
                    "Work email is required for Admin accounts");
        }

        UUID userId = UUID.randomUUID();
        Instant now = Instant.now();
        User user = new User(userId, phone, email, request.fullName().trim(), true, now);

        String qrDataUrl = null;
        String partnerApiKey = null;
        String totpSecret = null;
        boolean mfaEnabled = false;

        if (request.role().isAdmin()) {
            totpSecret = adminMfaService.generateBase32Secret();
            mfaEnabled = true;
            String otpAuthUri = adminMfaService.buildOtpAuthUri(email, totpSecret);
            qrDataUrl = renderQrDataUrl(otpAuthUri);
        } else if (request.role() == Role.PARTNER_API) {
            partnerApiKey = "tt_live_" + UUID.randomUUID().toString().replace("-", "");
        }

        user.configureEnrolledCredentials(
                rawUsername,
                passwordEncoder.encode(request.password()),
                true,
                totpSecret,
                mfaEnabled,
                partnerApiKey
        );

        UUID companyId = request.role().isBusiness() || request.role() == Role.PARTNER_API
                ? (request.companyId() != null ? request.companyId() : UUID.randomUUID())
                : null;

        userRepository.save(user);
        List<Role> assignedRoles = List.of(request.role());
        userRoleRepository.save(new UserRole(UUID.randomUUID(), userId, request.role(), companyId, now));

        return ResponseEntity.status(HttpStatus.CREATED).body(new CreateUserResponse(
                userId,
                user.getUsername(),
                user.getFullName(),
                user.getPhone(),
                assignedRoles,
                RolePortalResolver.resolveRedirectUrl(assignedRoles),
                true,
                companyId,
                qrDataUrl,
                partnerApiKey,
                now
        ));
    }

    @PatchMapping("/{userId}/status")
    @PreAuthorize("hasAnyRole('ADMIN_SUPER', 'ADMIN_SUPPORT')")
    @Transactional
    public ResponseEntity<UserSummary> updateStatus(
            @PathVariable("userId") UUID userId,
            @RequestBody StatusUpdateRequest request,
            Authentication authentication
    ) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ERR-AUTH-USER_NOT_FOUND", "User not found"));

        if (authentication != null && userId.equals(authentication.getPrincipal()) && !request.isActive()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ERR-VALIDATION",
                    "You cannot deactivate your own active Admin account");
        }

        user.setActive(request.isActive());
        userRepository.save(user);

        List<Role> roles = userRoleRepository.findByUserId(user.getId()).stream()
                .map(UserRole::getRole)
                .toList();
        return ResponseEntity.ok(new UserSummary(
                user.getId(), user.getUsername(), user.getFullName(), user.getPhone(),
                user.isActive(), user.isMfaEnabled(), user.isMustChangePassword(), roles, user.getCreatedAt()
        ));
    }

    @DeleteMapping("/{userId}")
    @PreAuthorize("hasRole('ADMIN_SUPER')")
    @Transactional
    public ResponseEntity<Map<String, Object>> terminateUser(
            @PathVariable("userId") UUID userId,
            Authentication authentication
    ) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ERR-AUTH-USER_NOT_FOUND", "User not found"));

        if (authentication != null && userId.equals(authentication.getPrincipal())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ERR-VALIDATION",
                    "You cannot terminate your own active Admin account");
        }

        userRoleRepository.deleteByUserId(userId);
        userRepository.delete(user);

        return ResponseEntity.ok(Map.of(
                "userId", userId,
                "terminated", true,
                "message", "User permanently deleted from database"
        ));
    }

    private String renderQrDataUrl(String otpAuthUri) {
        try {
            QRCodeWriter writer = new QRCodeWriter();
            BitMatrix matrix = writer.encode(otpAuthUri, BarcodeFormat.QR_CODE, 180, 180);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to render TOTP QR code", ex);
        }
    }

    public record CreateUserRequest(
            @NotBlank @Size(max = 120) String fullName,
            @NotBlank @Pattern(regexp = "^\\+?\\d{10,15}$", message = "Invalid Phone Number") String phone,
            @Size(max = 80) String username,
            @Email @Size(max = 255) String email,
            String password,
            @NotNull Role role,
            UUID companyId
    ) {
    }

    public record CreateUserResponse(
            UUID userId,
            String username,
            String fullName,
            String phone,
            List<Role> roles,
            String targetPortalUrl,
            boolean mustChangePassword,
            UUID companyId,
            String totpQrDataUrl,
            String partnerApiKey,
            Instant createdAt
    ) {
    }

    public record StatusUpdateRequest(boolean isActive) {
    }

    public record UserSummary(
            UUID userId,
            String username,
            String fullName,
            String phone,
            boolean isActive,
            boolean mfaEnabled,
            boolean mustChangePassword,
            List<Role> roles,
            Instant createdAt
    ) {
    }
}
