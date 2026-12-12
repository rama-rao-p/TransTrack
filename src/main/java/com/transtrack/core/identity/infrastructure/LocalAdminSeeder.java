package com.transtrack.core.identity.infrastructure;

import com.transtrack.core.identity.domain.Role;
import com.transtrack.core.identity.domain.User;
import com.transtrack.core.identity.domain.UserRole;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Seeds a default {@code ADMIN_SUPER} account in the {@code local} profile for testing TOTP MFA login.
 */
@Component
@Profile("local")
public class LocalAdminSeeder implements ApplicationRunner {

    public static final String LOCAL_ADMIN_EMAIL = "ramaraopothuganti@gmail.com";
    private static final Logger log = LoggerFactory.getLogger(LocalAdminSeeder.class);

    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AdminMfaService adminMfaService;

    public LocalAdminSeeder(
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

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.findByEmailIgnoreCase(LOCAL_ADMIN_EMAIL).isPresent()) {
            return;
        }
        UUID adminId = UUID.randomUUID();
        Instant now = Instant.now();
        String totpSecret = adminMfaService.generateBase32Secret();

        User admin = new User(
                adminId,
                "9000000001",
                LOCAL_ADMIN_EMAIL,
                "Platform Super Admin",
                true,
                now
        );
        admin.setUsername("superadmin");
        admin.configureAdminCredentials(passwordEncoder.encode("Rama&Rao@2027"), totpSecret, true);
        userRepository.save(admin);
        userRoleRepository.save(new UserRole(UUID.randomUUID(), adminId, Role.ADMIN_SUPER, null, now));

        log.info("Seeded local ADMIN_SUPER account ({}) with TOTP MFA enabled", LOCAL_ADMIN_EMAIL);
    }
}
