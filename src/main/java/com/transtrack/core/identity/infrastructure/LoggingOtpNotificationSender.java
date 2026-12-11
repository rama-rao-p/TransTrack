package com.transtrack.core.identity.infrastructure;

import com.transtrack.core.identity.application.OtpNotificationSender;
import com.transtrack.core.identity.domain.OtpPurpose;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

/**
 * Development/fallback SMS adapter that logs masked OTP dispatch without exposing PII or raw OTPs.
 */
@Component
@ConditionalOnMissingBean(OtpNotificationSender.class)
public class LoggingOtpNotificationSender implements OtpNotificationSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingOtpNotificationSender.class);

    @Override
    public void sendOtp(String phone, String otp, OtpPurpose purpose) {
        log.info("Dispatched {} OTP to {}", purpose, maskPhone(phone));
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() <= 4) {
            return "****";
        }
        return "*".repeat(phone.length() - 4) + phone.substring(phone.length() - 4);
    }
}
