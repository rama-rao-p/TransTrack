package com.transtrack.core.identity.infrastructure;

import com.transtrack.core.identity.application.OtpNotificationSender;
import com.transtrack.core.identity.domain.OtpPurpose;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Sends OTP notifications to an ntfy topic (public {@code ntfy.sh} or self-hosted ntfy).
 */
@Component
@ConditionalOnProperty(prefix = "transtrack.otp.ntfy", name = "enabled", havingValue = "true")
public class NtfyOtpNotificationSender implements OtpNotificationSender {

    private static final Logger log = LoggerFactory.getLogger(NtfyOtpNotificationSender.class);

    private final RestClient restClient;
    private final NtfyOtpProperties properties;

    public NtfyOtpNotificationSender(RestClient.Builder restClientBuilder, NtfyOtpProperties properties) {
        if (properties.topic().isBlank()) {
            throw new IllegalStateException("transtrack.otp.ntfy.topic must be set when ntfy is enabled");
        }
        this.restClient = restClientBuilder.baseUrl(properties.baseUrl()).build();
        this.properties = properties;
    }

    @Override
    public void sendOtp(String phone, String otp, OtpPurpose purpose) {
        String maskedPhone = maskPhone(phone);
        String body = "TransTrack %s OTP for %s: %s (valid for 5 min)".formatted(purpose, maskedPhone, otp);

        RestClient.RequestBodySpec request = restClient.post()
                .uri("/{topic}", properties.topic())
                .contentType(MediaType.TEXT_PLAIN)
                .header("Title", "TransTrack OTP (" + purpose + ")")
                .header("Priority", "high")
                .header("Tags", "key,lock");

        if (properties.accessToken() != null && !properties.accessToken().isBlank()) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + properties.accessToken());
        }

        request.body(body).retrieve().toBodilessEntity();
        log.info("Dispatched {} OTP to ntfy topic '{}' for {}", purpose, properties.topic(), maskedPhone);
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() <= 4) {
            return "****";
        }
        return "*".repeat(phone.length() - 4) + phone.substring(phone.length() - 4);
    }
}
