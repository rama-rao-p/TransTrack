package com.transtrack.core.identity.infrastructure;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for ntfy OTP push delivery (dev/testing).
 */
@ConfigurationProperties(prefix = "transtrack.otp.ntfy")
public record NtfyOtpProperties(
        boolean enabled,
        String baseUrl,
        String topic,
        String accessToken
) {
    public NtfyOtpProperties {
        if (baseUrl == null || baseUrl.isBlank()) {
            baseUrl = "https://ntfy.sh";
        }
        if (topic == null) {
            topic = "";
        }
    }
}
