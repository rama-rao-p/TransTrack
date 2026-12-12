package com.transtrack.core.fleet;

import com.transtrack.core.admin.AdminGovernanceStore;
import com.transtrack.core.admin.AdminGovernanceStore.DocInput;
import com.transtrack.core.admin.AdminGovernanceStore.RegisterVehicleCommand;
import com.transtrack.core.admin.AdminGovernanceStore.VehicleRecord;
import com.transtrack.core.identity.domain.Role;
import com.transtrack.core.identity.domain.User;
import com.transtrack.core.identity.domain.UserRole;
import com.transtrack.core.identity.infrastructure.JwtTokenService;
import com.transtrack.core.identity.infrastructure.UserRepository;
import com.transtrack.core.identity.infrastructure.UserRoleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class FleetControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdminGovernanceStore adminStore;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserRoleRepository userRoleRepository;

    @Autowired
    private JwtTokenService jwtTokenService;

    private UUID ownerId;
    private String ownerToken;
    private String customerToken;
    private VehicleRecord registeredVehicle;

    @BeforeEach
    void setup() {
        String suffix = String.valueOf(System.nanoTime()).substring(7, 13);
        ownerId = UUID.randomUUID();
        String ownerPhone = "9100" + suffix;
        Instant now = Instant.now();

        userRepository.save(new User(ownerId, ownerPhone, null, "Test Fleet Owner", true, now));
        userRoleRepository.save(new UserRole(UUID.randomUUID(), ownerId, Role.OWNER, null, now));
        ownerToken = jwtTokenService.generateAccessToken(ownerId, ownerPhone, List.of(Role.OWNER));

        UUID customerId = UUID.randomUUID();
        String custPhone = "9200" + suffix;
        userRepository.save(new User(customerId, custPhone, null, "Test Customer", true, now));
        userRoleRepository.save(new UserRole(UUID.randomUUID(), customerId, Role.CUSTOMER, null, now));
        customerToken = jwtTokenService.generateAccessToken(customerId, custPhone, List.of(Role.CUSTOMER));

        LocalDate exp = LocalDate.now().plusYears(1);
        registeredVehicle = adminStore.registerVehicleByOps(new RegisterVehicleCommand(
                ownerId,
                "Test Fleet Owner",
                ownerPhone,
                "KA05TT" + suffix.substring(0, 4),
                "HCV_14_WHEEL",
                "CLOSED_CONTAINER",
                16000,
                40.0,
                12.9716,
                77.5946,
                List.of(
                        new DocInput("RC_BOOK", "RC-1", exp),
                        new DocInput("INSURANCE", "INS-1", exp),
                        new DocInput("PERMIT", "PRM-1", exp),
                        new DocInput("FITNESS", "FIT-1", exp),
                        new DocInput("PUC", "PUC-1", exp)
                )
        ), "ops@transtrack.local");
    }

    @Test
    void enforcesSixPointValidationAndPublishesAvailableListingForCustomers() throws Exception {
        // 1. Missing driver/location/rate returns 422 with missingRequirements[]
        mockMvc.perform(patch("/api/v1/vehicles/" + registeredVehicle.vehicleId() + "/availability")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "available": true,
                                  "loadType": "FTL"
                                }
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.updated").value(false))
                .andExpect(jsonPath("$.missingRequirements", hasSize(3)));

        // 2. Owner invites/adds a driver whose phone matches an APPROVED driver in AdminGovernanceStore (9849077665)
        mockMvc.perform(post("/api/v1/drivers/invite")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Ramesh Naik",
                                  "phone": "9849077665",
                                  "licenseNumber": "AP0920190011223",
                                  "licenseExpiry": "2028-12-31",
                                  "selfDriver": false
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.relationshipStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.kycStatus").value("APPROVED"));

        // Fetch driverUserId
        String driversJson = mockMvc.perform(get("/api/v1/drivers")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String driverUserId = driversJson.replaceAll(".*\"driverUserId\":\"([^\"]+)\".*", "$1");

        // 3. Link driver to vehicle
        mockMvc.perform(post("/api/v1/vehicles/" + registeredVehicle.vehicleId() + "/assign-driver")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"driverUserId\": \"" + driverUserId + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedDriverId").value(driverUserId));

        // 4. Toggle AVAILABLE with all 6 requirements satisfied
        mockMvc.perform(patch("/api/v1/vehicles/" + registeredVehicle.vehicleId() + "/availability")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "available": true,
                                  "loadType": "FTL",
                                  "priceModel": "PER_TRIP",
                                  "priceAmount": 14500,
                                  "availableLocation": "Bengaluru"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updated").value(true))
                .andExpect(jsonPath("$.status").value("AVAILABLE"));

        // 5. Customer searches available vehicles and sees masked plate
        mockMvc.perform(get("/api/v1/listings/search?city=Bengaluru&loadType=FTL")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].availableLocation", hasItem("Bengaluru")));
    }
}
