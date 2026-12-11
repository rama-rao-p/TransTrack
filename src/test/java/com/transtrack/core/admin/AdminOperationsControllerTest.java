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

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
    void allowsSuperAdminToListAndApproveVehicle() throws Exception {
        when(tokenVerifier.verify("admin-token"))
                .thenReturn(Optional.of(new TokenVerifier.AuthenticatedPrincipal(UUID.randomUUID(), List.of("ADMIN_SUPER"))));

        UUID vehicleId = store.listVehicles().getFirst().vehicleId();

        mockMvc.perform(post("/api/v1/admin/kyc/vehicles/" + vehicleId + "/decision")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer admin-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "approved": true }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VERIFIED"))
                .andExpect(jsonPath("$.isVerified").value(true));
    }
}
