package com.transtrack.core.admin;

import com.transtrack.core.shared.api.GlobalExceptionHandler;
import com.transtrack.core.shared.security.SecurityConfig;
import com.transtrack.core.shared.security.TokenVerifier;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminOperationsController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class, AdminGovernanceStore.class})
class AdminOperationsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdminGovernanceStore store;

    @MockitoBean
    private TokenVerifier tokenVerifier;

    @Test
    void blocksCustomerTokenFromAdminEndpoints() throws Exception {
        when(tokenVerifier.verify("cust-token"))
                .thenReturn(Optional.of(new TokenVerifier.AuthenticatedPrincipal(UUID.randomUUID(), List.of("CUSTOMER"))));

        mockMvc.perform(get("/api/v1/admin/vehicles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer cust-token"))
                .andExpect(status().isForbidden());
    }

    @Test
    void forbidsSuperAdminFromOnboardingVehiclesOrApprovingDriverDl() throws Exception {
        when(tokenVerifier.verify("super-token"))
                .thenReturn(Optional.of(new TokenVerifier.AuthenticatedPrincipal(UUID.randomUUID(), List.of("ADMIN_SUPER"))));

        String exp = LocalDate.now().plusYears(1).toString();
        String payload = """
                {
                  "ownerName": "Suresh Reddy",
                  "ownerPhone": "9845011223",
                  "registrationNo": "TS09UB9911",
                  "categoryCode": "HCV_14_WHEEL",
                  "bodyTypeCode": "CLOSED_CONTAINER",
                  "capacityKg": 18000,
                  "capacityM3": 40.0,
                  "homeBaseLat": 17.385,
                  "homeBaseLng": 78.486,
                  "documents": [
                    { "docType": "RC_BOOK", "docNumber": "RC1", "expiresAt": "%s" },
                    { "docType": "INSURANCE", "docNumber": "IN1", "expiresAt": "%s" },
                    { "docType": "PERMIT", "docNumber": "PR1", "expiresAt": "%s" },
                    { "docType": "FITNESS", "docNumber": "FT1", "expiresAt": "%s" },
                    { "docType": "PUC", "docNumber": "PU1", "expiresAt": "%s" }
                  ]
                }
                """.formatted(exp, exp, exp, exp, exp);

        mockMvc.perform(post("/api/v1/admin/ops/vehicles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer super-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());

        UUID driverId = store.listDrivers().getFirst().driverId();
        mockMvc.perform(post("/api/v1/admin/ops/kyc/drivers/" + driverId + "/decision")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer super-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"approved\": true }"))
                .andExpect(status().isForbidden());
    }

    @Test
    void allowsAdminOpsToRegisterUnavailableVehicleWithFiveDocsAndVerifyDriverDl() throws Exception {
        when(tokenVerifier.verify("ops-token"))
                .thenReturn(Optional.of(new TokenVerifier.AuthenticatedPrincipal(UUID.randomUUID(), List.of("ADMIN_OPS"))));

        String exp = LocalDate.now().plusYears(1).toString();
        String payload = """
                {
                  "ownerName": "Suresh Reddy",
                  "ownerPhone": "9845011223",
                  "registrationNo": "TS09UB7788",
                  "categoryCode": "HCV_14_WHEEL",
                  "bodyTypeCode": "CLOSED_CONTAINER",
                  "capacityKg": 18000,
                  "capacityM3": 42.0,
                  "homeBaseLat": 17.385,
                  "homeBaseLng": 78.486,
                  "documents": [
                    { "docType": "RC_BOOK", "docNumber": "RC-7788", "expiresAt": "%s" },
                    { "docType": "INSURANCE", "docNumber": "INS-7788", "expiresAt": "%s" },
                    { "docType": "PERMIT", "docNumber": "PRM-7788", "expiresAt": "%s" },
                    { "docType": "FITNESS", "docNumber": "FIT-7788", "expiresAt": "%s" },
                    { "docType": "PUC", "docNumber": "PUC-7788", "expiresAt": "%s" }
                  ]
                }
                """.formatted(exp, exp, exp, exp, exp);

        mockMvc.perform(post("/api/v1/admin/ops/vehicles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer ops-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.isVerified").value(true))
                .andExpect(jsonPath("$.documents.length()").value(5));

        UUID pendingDriverId = store.listDrivers().stream()
                .filter(d -> "PENDING".equals(d.kycStatus()))
                .findFirst()
                .orElseThrow()
                .driverId();

        mockMvc.perform(post("/api/v1/admin/ops/kyc/drivers/" + pendingDriverId + "/decision")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer ops-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"approved\": true }"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kycStatus").value("APPROVED"));

        // ADMIN_OPS must be blocked from editing M05 platform thresholds
        mockMvc.perform(put("/api/v1/admin/master-data/configs/HOLD_DURATION_MIN")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer ops-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"value\": 45 }"))
                .andExpect(status().isForbidden());
    }
}
