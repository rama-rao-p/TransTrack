package com.transtrack.core.identity;

import com.transtrack.core.identity.domain.Role;
import com.transtrack.core.identity.domain.User;
import com.transtrack.core.identity.domain.UserRole;
import com.transtrack.core.identity.infrastructure.UserRepository;
import com.transtrack.core.identity.infrastructure.UserRoleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Public module facade for resolving or provisioning Driver accounts while preserving {@code users.phone} uniqueness.
 */
@Service
public class IdentityAccountBridge {

    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;

    public IdentityAccountBridge(UserRepository userRepository, UserRoleRepository userRoleRepository) {
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
    }

    @Transactional
    public DriverAccountResult ensureDriverAccount(String phone, String fullName) {
        String cleanPhone = phone.trim();
        Optional<User> existing = userRepository.findByPhone(cleanPhone);
        Instant now = Instant.now();

        if (existing.isPresent()) {
            User user = existing.get();
            grantRoleIfMissing(user.getId(), Role.DRIVER, now);
            return new DriverAccountResult(user.getId(), user.getFullName(), user.getPhone(), false);
        }

        UUID userId = UUID.randomUUID();
        User created = new User(userId, cleanPhone, null, fullName.trim(), true, now);
        userRepository.save(created);
        userRoleRepository.save(new UserRole(UUID.randomUUID(), userId, Role.DRIVER, null, now));
        return new DriverAccountResult(userId, created.getFullName(), created.getPhone(), true);
    }

    @Transactional
    public OwnerInfo grantSelfDriverRole(UUID ownerId) {
        User owner = userRepository.findById(ownerId)
                .orElseThrow(() -> new IllegalArgumentException("Owner user not found"));
        grantRoleIfMissing(ownerId, Role.DRIVER, Instant.now());
        return new OwnerInfo(owner.getId(), owner.getFullName(), owner.getPhone());
    }

    @Transactional(readOnly = true)
    public Optional<OwnerInfo> findUserSummary(UUID userId) {
        return userRepository.findById(userId)
                .map(u -> new OwnerInfo(u.getId(), u.getFullName(), u.getPhone()));
    }

    private void grantRoleIfMissing(UUID userId, Role role, Instant now) {
        boolean hasRole = userRoleRepository.findByUserId(userId).stream()
                .anyMatch(ur -> ur.getRole() == role);
        if (!hasRole) {
            userRoleRepository.save(new UserRole(UUID.randomUUID(), userId, role, null, now));
        }
    }

    public record DriverAccountResult(UUID userId, String fullName, String phone, boolean newlyCreated) {
    }

    public record OwnerInfo(UUID userId, String fullName, String phone) {
    }
}
