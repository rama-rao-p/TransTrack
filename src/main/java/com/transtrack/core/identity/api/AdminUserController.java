package com.transtrack.core.identity.api;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.transtrack.core.identity.domain.Role;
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
                            user.getFullName(),
                            user.getPhone(),
                            user.getEmail(),
                            user.isActive(),
                            user.isMfaEnabled(),
                            roles,
                            user.getCreatedAt()
                    );
                })
                .toList();
    }

    @PostMapping
    @Transactional
    public ResponseEntity<CreateUserResponse> createUser(
            @Valid @RequestBody CreateUserRequest request,
            Authentication authentication
    ) {
        boolean isSuperAdmin = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN_SUPER".equals(a.getAuthority()));

        if ((request.role().isAdmin() || request.role() == Role.PARTNER_API) && !isSuperAdmin) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ERR-AUTH-ROLE_NOT_ALLOWED",
                    "Only ADMIN_SUPER can provision Admin or Partner API accounts");
        }

        String phone = request.phone().trim();
        if (userRepository.findByPhone(phone).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "ERR-AUTH-PHONE_EXISTS",
                    "A user with this phone number already exists");
        }

        String email = request.email() != null && !request.email().isBlank() ? request.email().trim() : null;
        if (email != null && userRepository.findByEmailIgnoreCase(email).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "ERR-AUTH-EMAIL_EXISTS",
                    "A user with this email already exists");
        }

        if (request.role().isAdmin() && (email == null || request.password() == null || request.password().isBlank())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ERR-VALIDATION",
                    "Email and password are required for Admin accounts");
        }

        UUID userId = UUID.randomUUID();
        Instant now = Instant.now();
        User user = new User(userId, phone, email, request.fullName().trim(), true, now);

        String qrDataUrl = null;
        String partnerApiKey = null;

        if (request.role().isAdmin()) {
            String secret = adminMfaService.generateBase32Secret();
            user.configureAdminCredentials(passwordEncoder.encode(request.password()), secret, true);
            String otpAuthUri = adminMfaService.buildOtpAuthUri(email, secret);
            qrDataUrl = renderQrDataUrl(otpAuthUri);
        } else if (request.role() == Role.PARTNER_API) {
            partnerApiKey = "tt_live_" + UUID.randomUUID().toString().replace("-", "");
        }

        UUID companyId = request.role().isBusiness() || request.role() == Role.PARTNER_API
                ? (request.companyId() != null ? request.companyId() : UUID.randomUUID())
                : null;

        userRepository.save(user);
        userRoleRepository.save(new UserRole(UUID.randomUUID(), userId, request.role(), companyId, now));

        return ResponseEntity.status(HttpStatus.CREATED).body(new CreateUserResponse(
                userId,
                user.getFullName(),
                user.getPhone(),
                user.getEmail(),
                List.of(request.role()),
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
                user.getId(), user.getFullName(), user.getPhone(), user.getEmail(),
                user.isActive(), user.isMfaEnabled(), roles, user.getCreatedAt()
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
            @Email @Size(max = 255) String email,
            String password,
            @NotNull Role role,
            UUID companyId
    ) {
    }

    public record CreateUserResponse(
            UUID userId,
            String fullName,
            String phone,
            String email,
            List<Role> roles,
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
            String fullName,
            String phone,
            String email,
            boolean isActive,
            boolean mfaEnabled,
            List<Role> roles,
            Instant createdAt
    ) {
    }
}
