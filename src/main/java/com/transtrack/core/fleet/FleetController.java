package com.transtrack.core.fleet;

import com.transtrack.core.fleet.FleetStore.AvailabilityCommand;
import com.transtrack.core.fleet.FleetStore.AvailabilityResult;
import com.transtrack.core.fleet.FleetStore.InviteDriverCommand;
import com.transtrack.core.fleet.FleetStore.OwnerDriverView;
import com.transtrack.core.fleet.FleetStore.OwnerVehicleView;
import com.transtrack.core.fleet.FleetStore.PublicListingView;
import com.transtrack.core.identity.IdentityAccountBridge;
import com.transtrack.core.shared.exception.ApiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * M04-Fleet & M06-Listing endpoints for Vehicle Owners, Drivers, and Customer/Business vehicle search.
 */
@RestController
@RequestMapping("/api/v1")
public class FleetController {

    private final FleetStore fleetStore;
    private final IdentityAccountBridge identityBridge;

    public FleetController(FleetStore fleetStore, IdentityAccountBridge identityBridge) {
        this.fleetStore = fleetStore;
        this.identityBridge = identityBridge;
    }

    @GetMapping("/vehicles")
    @PreAuthorize("hasRole('OWNER')")
    public List<OwnerVehicleView> listMyVehicles(Authentication authentication) {
        UUID ownerId = requireUserId(authentication);
        String ownerPhone = resolvePhone(ownerId);
        return fleetStore.listOwnerVehicles(ownerId, ownerPhone);
    }

    @PatchMapping("/vehicles/{vehicleId}/availability")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<AvailabilityResult> toggleAvailability(
            @PathVariable UUID vehicleId,
            @Valid @RequestBody AvailabilityPayload payload,
            Authentication authentication
    ) {
        UUID ownerId = requireUserId(authentication);
        String ownerPhone = resolvePhone(ownerId);
        AvailabilityResult result = fleetStore.toggleAvailability(
                ownerId,
                ownerPhone,
                vehicleId,
                new AvailabilityCommand(
                        payload.available(),
                        payload.loadType(),
                        payload.priceModel(),
                        payload.priceAmount(),
                        payload.capacityKg(),
                        payload.capacityM3(),
                        payload.availableLocation()
                )
        );
        if (!result.updated()) {
            return ResponseEntity.unprocessableEntity().body(result);
        }
        return ResponseEntity.ok(result);
    }

    @PostMapping("/vehicles/{vehicleId}/assign-driver")
    @PreAuthorize("hasRole('OWNER')")
    public OwnerVehicleView assignDriver(
            @PathVariable UUID vehicleId,
            @Valid @RequestBody AssignDriverPayload payload,
            Authentication authentication
    ) {
        UUID ownerId = requireUserId(authentication);
        String ownerPhone = resolvePhone(ownerId);
        return fleetStore.linkDriverToVehicle(ownerId, ownerPhone, vehicleId, payload.driverUserId());
    }

    @GetMapping("/drivers")
    @PreAuthorize("hasRole('OWNER')")
    public List<OwnerDriverView> listMyDrivers(Authentication authentication) {
        UUID ownerId = requireUserId(authentication);
        return fleetStore.listOwnerDrivers(ownerId);
    }

    @PostMapping("/drivers/invite")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<OwnerDriverView> inviteOrAddDriver(
            @Valid @RequestBody InviteDriverPayload payload,
            Authentication authentication
    ) {
        UUID ownerId = requireUserId(authentication);
        OwnerDriverView created = fleetStore.inviteOrAddDriver(
                ownerId,
                new InviteDriverCommand(
                        payload.fullName(),
                        payload.phone(),
                        payload.licenseNumber(),
                        payload.licenseExpiry(),
                        payload.selfDriver()
                )
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/drivers/invitations")
    @PreAuthorize("hasAnyRole('DRIVER', 'OWNER')")
    public List<OwnerDriverView> listDriverInvitations(Authentication authentication) {
        UUID driverUserId = requireUserId(authentication);
        return fleetStore.listDriverInvitations(driverUserId);
    }

    @PostMapping("/drivers/invitations/{linkId}/accept")
    @PreAuthorize("hasAnyRole('DRIVER', 'OWNER')")
    public OwnerDriverView acceptDriverInvitation(
            @PathVariable UUID linkId,
            Authentication authentication
    ) {
        UUID driverUserId = requireUserId(authentication);
        return fleetStore.acceptInvitation(driverUserId, linkId);
    }

    @GetMapping("/listings/search")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'BIZ_ADMIN', 'BIZ_BOOKER', 'BIZ_APPROVER', 'BIZ_FINANCE', 'BIZ_VIEWER', 'PARTNER_API', 'ADMIN_SUPER', 'ADMIN_OPS')")
    public List<PublicListingView> searchAvailableListings(
            @RequestParam(required = false) String loadType,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) Integer minCapacityKg
    ) {
        return fleetStore.searchAvailableListings(loadType, city, minCapacityKg);
    }

    private UUID requireUserId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UUID userId)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "ERR-AUTH-UNAUTHORIZED", "Authentication required");
        }
        return userId;
    }

    private String resolvePhone(UUID userId) {
        return identityBridge.findUserSummary(userId)
                .map(IdentityAccountBridge.OwnerInfo::phone)
                .orElse(null);
    }

    public record AvailabilityPayload(
            boolean available,
            String loadType,
            String priceModel,
            BigDecimal priceAmount,
            Integer capacityKg,
            Double capacityM3,
            String availableLocation
    ) {}

    public record AssignDriverPayload(
            @NotNull(message = "driverUserId is required") UUID driverUserId
    ) {}

    public record InviteDriverPayload(
            String fullName,
            String phone,
            String licenseNumber,
            LocalDate licenseExpiry,
            boolean selfDriver
    ) {}
}
