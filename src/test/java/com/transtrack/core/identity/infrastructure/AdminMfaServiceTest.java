package com.transtrack.core.identity.infrastructure;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AdminMfaServiceTest {

    private final AdminMfaService mfaService = new AdminMfaService();

    @Test
    void verifiesLiveTotpCodeAndPreventsReplayWithinSameStep() {
        UUID userId = UUID.randomUUID();
        String secret = mfaService.generateBase32Secret();
        long currentStep = Instant.now().getEpochSecond() / 30L;
        String validCode = mfaService.generateCodeAtStep(secret, currentStep);

        assertThat(validCode).matches("^\\d{6}$");
        assertThat(mfaService.verifyCode(userId, secret, validCode)).isTrue();
        // Replay in same 30s window must be rejected
        assertThat(mfaService.verifyCode(userId, secret, validCode)).isFalse();
    }

    @Test
    void rejectsWrongTotpCode() {
        UUID userId = UUID.randomUUID();
        String secret = mfaService.generateBase32Secret();
        long currentStep = Instant.now().getEpochSecond() / 30L;
        String validCode = mfaService.generateCodeAtStep(secret, currentStep);
        String wrongCode = "000000".equals(validCode) ? "111111" : "000000";

        assertThat(mfaService.verifyCode(userId, secret, wrongCode)).isFalse();
    }
}
