package com.transtrack.core.identity.api;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.transtrack.core.identity.domain.User;
import com.transtrack.core.identity.infrastructure.AdminMfaService;
import com.transtrack.core.identity.infrastructure.LocalAdminSeeder;
import com.transtrack.core.identity.infrastructure.UserRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.ByteArrayOutputStream;

/**
 * Local-dev-only endpoint serving a PNG QR code for the seeded {@code ADMIN_SUPER} TOTP MFA secret.
 */
@RestController
@Profile("local")
@RequestMapping("/api/v1/auth/admin")
public class LocalAdminMfaSetupController {

    private final UserRepository userRepository;
    private final AdminMfaService adminMfaService;

    public LocalAdminMfaSetupController(UserRepository userRepository, AdminMfaService adminMfaService) {
        this.userRepository = userRepository;
        this.adminMfaService = adminMfaService;
    }

    @GetMapping("/local-mfa-setup")
    public ResponseEntity<SetupResponse> getLocalSetup() {
        User admin = userRepository.findByEmailIgnoreCase(LocalAdminSeeder.LOCAL_ADMIN_EMAIL)
                .orElseThrow();
        String otpAuthUri = adminMfaService.buildOtpAuthUri(admin.getEmail(), admin.getTotpSecret());
        return ResponseEntity.ok(new SetupResponse(admin.getEmail(), otpAuthUri));
    }

    @GetMapping(value = "/local-mfa-qr", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> getLocalQrPng() throws Exception {
        User admin = userRepository.findByEmailIgnoreCase(LocalAdminSeeder.LOCAL_ADMIN_EMAIL)
                .orElseThrow();
        String otpAuthUri = adminMfaService.buildOtpAuthUri(admin.getEmail(), admin.getTotpSecret());

        QRCodeWriter writer = new QRCodeWriter();
        BitMatrix matrix = writer.encode(otpAuthUri, BarcodeFormat.QR_CODE, 220, 220);
        ByteArrayOutputStream pngOut = new ByteArrayOutputStream();
        MatrixToImageWriter.writeToStream(matrix, "PNG", pngOut);

        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .body(pngOut.toByteArray());
    }

    public record SetupResponse(String email, String otpAuthUri) {
    }
}
