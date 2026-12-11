package com.transtrack.core.identity.application;

import com.transtrack.core.identity.domain.OtpPurpose;
import com.transtrack.core.identity.domain.User;
import com.transtrack.core.identity.infrastructure.OtpService;
import com.transtrack.core.identity.infrastructure.UserRepository;
import com.transtrack.core.shared.exception.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SendOtpUseCaseTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private OtpRateLimiter rateLimiter;

    @Mock
    private OtpService otpService;

    @Mock
    private OtpNotificationSender notificationSender;

    private SendOtpUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new SendOtpUseCase(userRepository, rateLimiter, otpService, notificationSender);
    }

    @Test
    void registerPurposeSendsOtpWithoutRequiringExistingUser() {
        UUID challengeId = UUID.randomUUID();
        Instant now = Instant.now();
        when(otpService.createAndStoreChallenge("+919876543210", OtpPurpose.REGISTER))
                .thenReturn(new OtpService.GeneratedOtp(challengeId, "123456", now.plusSeconds(300), now));

        SendOtpUseCase.Result result = useCase.execute(" +919876543210 ", OtpPurpose.REGISTER, "10.0.0.1");

        assertThat(result.challengeId()).isEqualTo(challengeId);
        verify(rateLimiter).checkAndConsume("+919876543210", "10.0.0.1", OtpPurpose.REGISTER);
        verify(notificationSender).sendOtp("+919876543210", "123456", OtpPurpose.REGISTER);
        verifyNoInteractions(userRepository);
    }

    @Test
    void loginPurposeRejectsUnknownPhoneWithNotFound() {
        when(userRepository.findByPhone("+919876543210")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.execute("+919876543210", OtpPurpose.LOGIN, "10.0.0.1"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(apiEx.getCode()).isEqualTo("ERR-AUTH-USER_NOT_FOUND");
                });
        verifyNoInteractions(otpService, notificationSender);
    }

    @Test
    void loginPurposeRejectsInactiveUserWithForbidden() {
        User inactive = new User(UUID.randomUUID(), "+919876543210", null, "Test User", false, Instant.now());
        when(userRepository.findByPhone("+919876543210")).thenReturn(Optional.of(inactive));

        assertThatThrownBy(() -> useCase.execute("+919876543210", OtpPurpose.LOGIN, "10.0.0.1"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(apiEx.getCode()).isEqualTo("ERR-AUTH-ACCOUNT_INACTIVE");
                });
        verifyNoInteractions(otpService, notificationSender);
    }
}
