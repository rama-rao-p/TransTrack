package com.transtrack.core.identity.api;

import com.transtrack.core.identity.api.dto.AddressLookupResponse;
import com.transtrack.core.identity.api.dto.AdminLoginRequest;
import com.transtrack.core.identity.api.dto.AdminLoginResponse;
import com.transtrack.core.identity.api.dto.AuthResponse;
import com.transtrack.core.identity.api.dto.RegisterRequest;
import com.transtrack.core.identity.api.dto.SendOtpRequest;
import com.transtrack.core.identity.api.dto.SendOtpResponse;
import com.transtrack.core.identity.api.dto.VerifyOtpRequest;
import com.transtrack.core.identity.api.dto.VerifyOtpResponse;
import com.transtrack.core.identity.application.AdminLoginUseCase;
import com.transtrack.core.identity.application.RegisterUseCase;
import com.transtrack.core.identity.application.SendOtpUseCase;
import com.transtrack.core.identity.application.VerifyOtpUseCase;
import com.transtrack.core.identity.infrastructure.LocationLookupService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public authentication endpoints for M01-Identity.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final SendOtpUseCase sendOtpUseCase;
    private final VerifyOtpUseCase verifyOtpUseCase;
    private final RegisterUseCase registerUseCase;
    private final AdminLoginUseCase adminLoginUseCase;
    private final LocationLookupService locationLookupService;

    public AuthController(
            SendOtpUseCase sendOtpUseCase,
            VerifyOtpUseCase verifyOtpUseCase,
            RegisterUseCase registerUseCase,
            AdminLoginUseCase adminLoginUseCase,
            LocationLookupService locationLookupService
    ) {
        this.sendOtpUseCase = sendOtpUseCase;
        this.verifyOtpUseCase = verifyOtpUseCase;
        this.registerUseCase = registerUseCase;
        this.adminLoginUseCase = adminLoginUseCase;
        this.locationLookupService = locationLookupService;
    }

    @PostMapping("/otp/send")
    public ResponseEntity<SendOtpResponse> sendOtp(
            @Valid @RequestBody SendOtpRequest request,
            HttpServletRequest httpRequest
    ) {
        String clientIp = extractClientIp(httpRequest);
        SendOtpUseCase.Result result = sendOtpUseCase.execute(request.phone(), request.purpose(), clientIp);
        return ResponseEntity.ok(new SendOtpResponse(result.challengeId(), result.expiresAt(), result.serverTime()));
    }

    @PostMapping("/otp/verify")
    public ResponseEntity<VerifyOtpResponse> verifyOtp(@Valid @RequestBody VerifyOtpRequest request) {
        VerifyOtpUseCase.Result result = verifyOtpUseCase.execute(request.phone(), request.purpose(), request.otp());
        return ResponseEntity.ok(new VerifyOtpResponse(
                result.verified(),
                result.registrationRequired(),
                result.tempToken(),
                result.accessToken(),
                result.userId(),
                result.fullName(),
                result.roles(),
                result.serverTime()
        ));
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        RegisterUseCase.Result result = registerUseCase.execute(new RegisterUseCase.Command(
                request.tempToken(),
                request.firstName(),
                request.lastName(),
                request.pinCode(),
                request.addressLine1(),
                request.addressLine2(),
                request.city(),
                request.state(),
                request.country(),
                request.latitude(),
                request.longitude(),
                request.email(),
                request.role()
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(new AuthResponse(
                result.userId(),
                result.phone(),
                result.fullName(),
                result.pinCode(),
                result.addressLine1(),
                result.addressLine2(),
                result.city(),
                result.state(),
                result.country(),
                result.roles(),
                result.accessToken(),
                result.serverTime()
        ));
    }

    @GetMapping("/location/reverse")
    public ResponseEntity<AddressLookupResponse> reverseGeocode(
            @RequestParam("lat") double lat,
            @RequestParam("lon") double lon
    ) {
        return ResponseEntity.ok(locationLookupService.reverseGeocode(lat, lon));
    }

    @GetMapping("/location/pincode/{pinCode}")
    public ResponseEntity<AddressLookupResponse> lookupPinCode(@PathVariable("pinCode") String pinCode) {
        return ResponseEntity.ok(locationLookupService.lookupIndianPinCode(pinCode));
    }

    @PostMapping("/admin/login")
    public ResponseEntity<AdminLoginResponse> adminLogin(@Valid @RequestBody AdminLoginRequest request) {
        AdminLoginUseCase.Result result = adminLoginUseCase.execute(request.email(), request.password(), request.totp());
        return ResponseEntity.ok(new AdminLoginResponse(
                result.userId(),
                result.email(),
                result.fullName(),
                result.roles(),
                result.mustChangePassword(),
                result.accessToken(),
                result.serverTime()
        ));
    }

    private String extractClientIp(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return forwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
