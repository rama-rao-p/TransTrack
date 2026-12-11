package com.transtrack.core.identity.infrastructure;

import com.transtrack.core.identity.domain.OtpPurpose;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class NtfyOtpNotificationSenderTest {

    @Test
    void postsMaskedOtpNotificationToNtfyTopic() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        NtfyOtpProperties properties = new NtfyOtpProperties(
                true,
                "https://ntfy.sh",
                "transtrack-test-topic",
                "secret-token"
        );
        NtfyOtpNotificationSender sender = new NtfyOtpNotificationSender(builder, properties);

        server.expect(requestTo("https://ntfy.sh/transtrack-test-topic"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Title", "TransTrack OTP (REGISTER)"))
                .andExpect(header("Priority", "high"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer secret-token"))
                .andExpect(content().contentType(MediaType.TEXT_PLAIN))
                .andExpect(content().string("TransTrack REGISTER OTP for *********3210: 654321 (valid for 5 min)"))
                .andRespond(withSuccess());

        sender.sendOtp("+919876543210", "654321", OtpPurpose.REGISTER);

        server.verify();
    }
}
