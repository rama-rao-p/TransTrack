package com.transtrack.core.identity.api;

import com.transtrack.core.identity.domain.Role;
import com.transtrack.core.identity.domain.User;
import com.transtrack.core.identity.domain.UserRole;
import com.transtrack.core.identity.infrastructure.UserRepository;
import com.transtrack.core.identity.infrastructure.UserRoleRepository;
import com.transtrack.core.shared.exception.ApiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Restricted to ADMIN_OPS for onboarding Vehicle Owners while preserving users.phone uniqueness.
 */
@RestController
@RequestMapping("/api/v1/admin/ops/owners")
@PreAuthorize("hasRole('ADMIN_OPS')")
public class AdminOpsOwnerController {

    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminOpsOwnerController(
            UserRepository userRepository,
            UserRoleRepository userRoleRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<OwnerSummary> listOwners() {
        return userRepository.findAll().stream()
                .filter(User::isActive)
                .filter(u -> userRoleRepository.findByUserId(u.getId()).stream()
                        .anyMatch(r -> r.getRole() == Role.OWNER))
                .map(u -> new OwnerSummary(u.getId(), u.getFullName(), u.getPhone(), u.getCity(), u.getState()))
                .toList();
    }

    @PostMapping
    @Transactional
    public ResponseEntity<OwnerSummary> onboardOwner(@Valid @RequestBody OnboardOwnerPayload body) {
        String phone = body.phone().trim();
        Instant now = Instant.now();
        boolean wantsCredentials = body.password() != null && !body.password().isBlank();
        String username = null;
        if (wantsCredentials) {
            username = body.username() != null && !body.username().isBlank()
                    ? body.username().trim().toLowerCase()
                    : "owner_" + phone;
            Optional<User> taken = userRepository.findByUsernameIgnoreCase(username);
            if (taken.isPresent() && !taken.get().getPhone().equals(phone)) {
                throw new ApiException(HttpStatus.CONFLICT, "ERR-AUTH-USERNAME_EXISTS",
                        "A user with this username already exists");
            }
        }

        // Rule 1: Keep users.phone UNIQUE. Reuse existing account if present, else create new User.
        Optional<User> existingOpt = userRepository.findByPhone(phone);
        User owner;
        if (existingOpt.isPresent()) {
            owner = existingOpt.get();
            boolean alreadyOwner = userRoleRepository.findByUserId(owner.getId()).stream()
                    .anyMatch(r -> r.getRole() == Role.OWNER);
            if (alreadyOwner) {
                throw new ApiException(HttpStatus.CONFLICT, "ERR-AUTH-PHONE_EXISTS",
                        "This phone number is already registered as a Vehicle Owner");
            }
            userRoleRepository.save(new UserRole(UUID.randomUUID(), owner.getId(), Role.OWNER, null, now));
            if (wantsCredentials && owner.getPasswordHash() == null) {
                owner.configureEnrolledCredentials(username, passwordEncoder.encode(body.password()),
                        true, null, false, null);
                userRepository.save(owner);
            }
        } else {
            UUID userId = UUID.randomUUID();
            owner = new User(
                    userId, phone, null, body.fullName().trim(), true,
                    body.pinCode() != null ? body.pinCode().trim() : null,
                    body.addressLine1() != null ? body.addressLine1().trim() : null,
                    null,
                    body.city() != null ? body.city().trim() : null,
                    body.state() != null ? body.state().trim() : null,
                    "India", null, null, now
            );
            if (wantsCredentials) {
                owner.configureEnrolledCredentials(username, passwordEncoder.encode(body.password()),
                        true, null, false, null);
            }
            userRepository.save(owner);
            userRoleRepository.save(new UserRole(UUID.randomUUID(), userId, Role.OWNER, null, now));
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(
                new OwnerSummary(owner.getId(), owner.getFullName(), owner.getPhone(), owner.getCity(), owner.getState())
        );
    }

    public record OnboardOwnerPayload(
            @NotBlank @Size(max = 120) String fullName,
            @NotBlank @Pattern(regexp = "^\\d{10}$", message = "Invalid Phone Number") String phone,
            @NotBlank String kycDocType,
            @NotBlank String kycDocNumber,
            String pinCode,
            String addressLine1,
            String city,
            String state,
            String username,
            String password
    ) {}

    public record OwnerSummary(UUID ownerId, String fullName, String phone, String city, String state) {}
}
