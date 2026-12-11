package com.transtrack.core.identity.application;

import com.transtrack.core.identity.domain.OtpPurpose;

/**
 * Port for dispatching OTP messages via the Notification Service / SMS gateway.
 */
public interface OtpNotificationSender {

    void sendOtp(String phone, String otp, OtpPurpose purpose);
}
