package com.transtrack.core.identity.api;

import com.transtrack.core.identity.api.dto.AddressLookupResponse;
import com.transtrack.core.identity.application.AdminLoginUseCase;
import com.transtrack.core.identity.application.RegisterUseCase;
import com.transtrack.core.identity.application.SendOtpUseCase;
import com.transtrack.core.identity.application.VerifyOtpUseCase;
import com.transtrack.core.identity.domain.OtpPurpose;
import com.transtrack.core.identity.domain.Role;
import com.transtrack.core.identity.infrastructure.LocationLookupService;
import com.transtrack.core.shared.api.GlobalExceptionHandler;
import com.transtrack.core.shared.exception.ApiException;
import com.transtrack.core.shared.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SendOtpUseCase sendOtpUseCase;

    @MockitoBean
    private VerifyOtpUseCase verifyOtpUseCase;

    @MockitoBean
    private RegisterUseCase registerUseCase;

    @MockitoBean
    private AdminLoginUseCase adminLoginUseCase;

    @MockitoBean
    private LocationLookupService locationLookupService;

    @Test
    void returns200OnValidSendOtpRequest() throws Exception {
        UUID challengeId = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-11T06:00:00Z");
        when(sendOtpUseCase.execute(eq("+919876543210"), eq(OtpPurpose.REGISTER), anyString()))
                .thenReturn(new SendOtpUseCase.Result(challengeId, now.plusSeconds(300), now));

        mockMvc.perform(post("/api/v1/auth/otp/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "phone": "+919876543210",
                                  "purpose": "REGISTER"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.challengeId").value(challengeId.toString()))
                .andExpect(jsonPath("$.expiresAt").exists())
                .andExpect(jsonPath("$.serverTime").exists());
    }

    @Test
    void returns429WithStandardErrorEnvelopeWhenRateLimited() throws Exception {
        when(sendOtpUseCase.execute(eq("+919876543210"), eq(OtpPurpose.LOGIN), anyString()))
                .thenThrow(new ApiException(HttpStatus.TOO_MANY_REQUESTS, "ERR-AUTH-OTP_LOCKED", "Too many OTP requests."));

        mockMvc.perform(post("/api/v1/auth/otp/send")
                        .header("X-Trace-Id", "trace-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "phone": "+919876543210",
                                  "purpose": "LOGIN"
                                }
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("ERR-AUTH-OTP_LOCKED"))
                .andExpect(jsonPath("$.message").value("Too many OTP requests."))
                .andExpect(jsonPath("$.traceId").value("trace-123"));
    }

    @Test
    void returns400WithStandardErrorEnvelopeOnInvalidPhone() throws Exception {
        mockMvc.perform(post("/api/v1/auth/otp/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "phone": "abc",
                                  "purpose": "REGISTER"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR-VALIDATION"))
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.traceId").isNotEmpty());
    }

    @Test
    void permitsStaticIndexPageWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk());
    }

    @Test
    void verifiesOtpForRegistrationAndReturnsTempToken() throws Exception {
        Instant now = Instant.parse("2026-12-11T06:00:00Z");
        when(verifyOtpUseCase.execute("+919876543210", OtpPurpose.REGISTER, "123456"))
                .thenReturn(new VerifyOtpUseCase.Result(true, true, "temp-tok", null, null, null, List.of(), now));

        mockMvc.perform(post("/api/v1/auth/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "phone": "+919876543210",
                                  "purpose": "REGISTER",
                                  "otp": "123456"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true))
                .andExpect(jsonPath("$.registrationRequired").value(true))
                .andExpect(jsonPath("$.tempToken").value("temp-tok"));
    }

    @Test
    void registersUserWithNamePinCodeAndAddress() throws Exception {
        UUID userId = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-11T06:00:00Z");
        when(registerUseCase.execute(new RegisterUseCase.Command(
                "temp-tok", "Ravi", "Kumar", "560001",
                "12 MG Road", "Shivaji Nagar", "Bengaluru", "Karnataka", "India",
                12.9716, 77.5946, null, Role.CUSTOMER)))
                .thenReturn(new RegisterUseCase.Result(
                        userId, "+919876543210", "Ravi Kumar", "560001",
                        "12 MG Road", "Shivaji Nagar", "Bengaluru", "Karnataka", "India",
                        List.of(Role.CUSTOMER), "jwt-token", now));

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tempToken": "temp-tok",
                                  "firstName": "Ravi",
                                  "lastName": "Kumar",
                                  "pinCode": "560001",
                                  "addressLine1": "12 MG Road",
                                  "addressLine2": "Shivaji Nagar",
                                  "city": "Bengaluru",
                                  "state": "Karnataka",
                                  "country": "India",
                                  "latitude": 12.9716,
                                  "longitude": 77.5946,
                                  "role": "CUSTOMER"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(userId.toString()))
                .andExpect(jsonPath("$.fullName").value("Ravi Kumar"))
                .andExpect(jsonPath("$.city").value("Bengaluru"))
                .andExpect(jsonPath("$.state").value("Karnataka"))
                .andExpect(jsonPath("$.country").value("India"))
                .andExpect(jsonPath("$.pinCode").value("560001"))
                .andExpect(jsonPath("$.accessToken").value("jwt-token"));
    }

    @Test
    void reverseGeocodesCoordinatesToAddress() throws Exception {
        when(locationLookupService.reverseGeocode(12.9716, 77.5946))
                .thenReturn(new AddressLookupResponse(true, "MG Road", "Ashok Nagar", "Bengaluru", "Karnataka", "India", "560001"));

        mockMvc.perform(get("/api/v1/auth/location/reverse")
                        .param("lat", "12.9716")
                        .param("lon", "77.5946"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolved").value(true))
                .andExpect(jsonPath("$.city").value("Bengaluru"))
                .andExpect(jsonPath("$.state").value("Karnataka"))
                .andExpect(jsonPath("$.country").value("India"));
    }

    @Test
    void permitsAdminLoginPageAndAuthenticatesWithTotp() throws Exception {
        mockMvc.perform(get("/admin/login.html"))
                .andExpect(status().isOk());

        UUID adminId = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-11T06:00:00Z");
        when(adminLoginUseCase.execute("admin@transtrack.local", "Admin@123", "123456"))
                .thenReturn(new AdminLoginUseCase.Result(
                        adminId, "admin@transtrack.local", "Platform Super Admin",
                        List.of(Role.ADMIN_SUPER), false, "admin-jwt", now));

        mockMvc.perform(post("/api/v1/auth/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "admin@transtrack.local",
                                  "password": "Admin@123",
                                  "totp": "123456"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("admin@transtrack.local"))
                .andExpect(jsonPath("$.roles[0]").value("ADMIN_SUPER"))
                .andExpect(jsonPath("$.accessToken").value("admin-jwt"));
    }
}
