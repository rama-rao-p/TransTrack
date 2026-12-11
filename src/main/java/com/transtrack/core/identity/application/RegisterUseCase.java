package com.transtrack.core.identity.application;

import com.transtrack.core.identity.domain.Role;
import com.transtrack.core.identity.domain.User;
import com.transtrack.core.identity.domain.UserRole;
import com.transtrack.core.identity.infrastructure.JwtTokenService;
import com.transtrack.core.identity.infrastructure.UserRepository;
import com.transtrack.core.identity.infrastructure.UserRoleRepository;
import com.transtrack.core.shared.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Completes phone-first registration with Name, Address, PIN code, and Role (US-M01-02).
 */
@Service
public class RegisterUseCase {

    private final VerificationTokenStore verificationTokenStore;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final JwtTokenService jwtTokenService;

    public RegisterUseCase(
            VerificationTokenStore verificationTokenStore,
            UserRepository userRepository,
            UserRoleRepository userRoleRepository,
            JwtTokenService jwtTokenService
    ) {
        this.verificationTokenStore = verificationTokenStore;
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.jwtTokenService = jwtTokenService;
    }

    @Transactional
    public Result execute(Command command) {
        String phone = verificationTokenStore.consumePhone(command.tempToken())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "ERR-AUTH-TOKEN_INVALID",
                        "OTP verification expired or invalid. Please verify OTP again."
                ));

        if (userRepository.findByPhone(phone).isPresent()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "ERR-AUTH-PHONE_EXISTS",
                    "An account with this phone number already exists"
            );
        }

        String fullName = (command.firstName().trim() + " " + command.lastName().trim()).trim();
        Instant now = Instant.now();
        UUID userId = UUID.randomUUID();
        Role role = command.role() != null ? command.role() : Role.CUSTOMER;

        User user = new User(
                userId,
                phone,
                trimToNull(command.email()),
                fullName,
                true,
                command.pinCode().trim(),
                command.addressLine1().trim(),
                trimToNull(command.addressLine2()),
                command.city().trim(),
                command.state().trim(),
                command.country().trim(),
                command.latitude(),
                command.longitude(),
                now
        );
        userRepository.save(user);
        userRoleRepository.save(new UserRole(UUID.randomUUID(), userId, role, null, now));

        List<Role> roles = List.of(role);
        String accessToken = jwtTokenService.generateAccessToken(userId, phone, roles);
        return new Result(userId, phone, fullName, user.getPinCode(), user.getAddressLine1(),
                user.getAddressLine2(), user.getCity(), user.getState(), user.getCountry(),
                roles, accessToken, now);
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    public record Command(
            String tempToken,
            String firstName,
            String lastName,
            String pinCode,
            String addressLine1,
            String addressLine2,
            String city,
            String state,
            String country,
            Double latitude,
            Double longitude,
            String email,
            Role role
    ) {
    }

    public record Result(
            UUID userId,
            String phone,
            String fullName,
            String pinCode,
            String addressLine1,
            String addressLine2,
            String city,
            String state,
            String country,
            List<Role> roles,
            String accessToken,
            Instant serverTime
    ) {
    }
}
