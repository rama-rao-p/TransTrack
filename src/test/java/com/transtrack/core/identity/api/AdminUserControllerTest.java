package com.transtrack.core.identity.api;

import com.transtrack.core.identity.domain.User;
import com.transtrack.core.identity.infrastructure.AdminMfaService;
import com.transtrack.core.identity.infrastructure.UserRepository;
import com.transtrack.core.identity.infrastructure.UserRoleRepository;
import com.transtrack.core.shared.api.GlobalExceptionHandler;
import com.transtrack.core.shared.security.SecurityConfig;
import com.transtrack.core.shared.security.TokenVerifier;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminUserController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class AdminUserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private UserRoleRepository userRoleRepository;

    @MockitoBean
    private AdminMfaService adminMfaService;

    @MockitoBean
    private TokenVerifier tokenVerifier;

    @Test
    void superAdminTerminatesAnotherUserFromDatabase() throws Exception {
        UUID superId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        User target = new User(targetId, "8900231020", "ops@transtrack.local", "chari", true, Instant.now());

        when(tokenVerifier.verify("super-token"))
                .thenReturn(Optional.of(new TokenVerifier.AuthenticatedPrincipal(superId, List.of("ADMIN_SUPER"))));
        when(userRepository.findById(targetId)).thenReturn(Optional.of(target));

        mockMvc.perform(delete("/api/v1/admin/users/" + targetId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer super-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.terminated").value(true));

        verify(userRoleRepository).deleteByUserId(targetId);
        verify(userRepository).delete(target);
    }

    @Test
    void blocksSelfTerminationAndNonSuperAdminTermination() throws Exception {
        UUID superId = UUID.randomUUID();
        User self = new User(superId, "9000000001", null, "Platform Super Admin", true, Instant.now());

        when(tokenVerifier.verify("super-token"))
                .thenReturn(Optional.of(new TokenVerifier.AuthenticatedPrincipal(superId, List.of("ADMIN_SUPER"))));
        when(userRepository.findById(superId)).thenReturn(Optional.of(self));

        mockMvc.perform(delete("/api/v1/admin/users/" + superId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer super-token"))
                .andExpect(status().isBadRequest());

        when(tokenVerifier.verify("ops-token"))
                .thenReturn(Optional.of(new TokenVerifier.AuthenticatedPrincipal(UUID.randomUUID(), List.of("ADMIN_OPS"))));

        mockMvc.perform(delete("/api/v1/admin/users/" + UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer ops-token"))
                .andExpect(status().isForbidden());
    }
}
