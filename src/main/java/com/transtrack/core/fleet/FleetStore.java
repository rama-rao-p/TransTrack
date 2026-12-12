package com.transtrack.core.fleet;

import com.transtrack.core.admin.AdminGovernanceStore;
import com.transtrack.core.admin.AdminGovernanceStore.ComplianceDoc;
import com.transtrack.core.admin.AdminGovernanceStore.DriverKyc;
import com.transtrack.core.admin.AdminGovernanceStore.VehicleRecord;
import com.transtrack.core.identity.IdentityAccountBridge;
import com.transtrack.core.identity.IdentityAccountBridge.DriverAccountResult;
import com.transtrack.core.identity.IdentityAccountBridge.OwnerInfo;
import com.transtrack.core.shared.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * M04-Fleet & M06-Listing store: Owner-Driver relationships, Driver consent, Vehicle-Driver links,
 * 6-point availability validation, and Customer/Business vehicle search.
 */
@Service
public class FleetStore {

    private final AdminGovernanceStore adminStore;
    private final IdentityAccountBridge identityBridge;

    private final Map<UUID, DriverProfile> driversByUserId = new ConcurrentHashMap<>();
    private final Map<UUID, OwnerDriverLink> ownerDriverLinks = new ConcurrentHashMap<>();
    private final Map<UUID, VehicleDriverLink> vehicleDriverLinks = new ConcurrentHashMap<>();
    private final Map<UUID, VehicleListing> listingsByVehicleId = new ConcurrentHashMap<>();

    public FleetStore(AdminGovernanceStore adminStore, IdentityAccountBridge identityBridge) {
        this.adminStore = adminStore;
        this.identityBridge = identityBridge;
    }

    public synchronized List<OwnerVehicleView> listOwnerVehicles(UUID ownerId, String ownerPhone) {
        return adminStore.listVehicles().stream()
                .filter(v -> isOwnedBy(v, ownerId, ownerPhone))
                .map(v -> toOwnerVehicleView(v))
                .toList();
    }

    public synchronized OwnerDriverView inviteOrAddDriver(UUID ownerId, InviteDriverCommand cmd) {
        OwnerInfo owner = identityBridge.findUserSummary(ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ERR-AUTH-USER_NOT_FOUND", "Owner not found"));
        Instant now = Instant.now();

        if (cmd.selfDriver()) {
            identityBridge.grantSelfDriverRole(ownerId);
            DriverProfile profile = ensureDriverProfile(
                    ownerId, owner.fullName(), owner.phone(), cmd.licenseNumber(), cmd.licenseExpiry(), now);
            OwnerDriverLink existing = findOwnerDriverLink(ownerId, profile.userId()).orElse(null);
            if (existing == null) {
                existing = new OwnerDriverLink(
                        UUID.randomUUID(), ownerId, owner.fullName(), profile.userId(),
                        "ACTIVE", true, now, now);
                ownerDriverLinks.put(existing.linkId(), existing);
            }
            return toOwnerDriverView(existing, profile);
        }

        if (cmd.phone() == null || !cmd.phone().trim().matches("^\\d{10}$")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ERR-VALIDATION", "Valid 10-digit phone number is required");
        }
        if (cmd.fullName() == null || cmd.fullName().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ERR-VALIDATION", "Driver full name is required");
        }

        DriverAccountResult account = identityBridge.ensureDriverAccount(cmd.phone().trim(), cmd.fullName().trim());
        DriverProfile profile = ensureDriverProfile(
                account.userId(), account.fullName(), account.phone(), cmd.licenseNumber(), cmd.licenseExpiry(), now);

        Optional<OwnerDriverLink> existing = findOwnerDriverLink(ownerId, profile.userId());
        if (existing.isPresent()) {
            return toOwnerDriverView(existing.get(), profile);
        }

        String status = account.newlyCreated() ? "ACTIVE" : "INVITED";
        OwnerDriverLink link = new OwnerDriverLink(
                UUID.randomUUID(),
                ownerId,
                owner.fullName(),
                profile.userId(),
                status,
                false,
                now,
                "ACTIVE".equals(status) ? now : null
        );
        ownerDriverLinks.put(link.linkId(), link);
        return toOwnerDriverView(link, profile);
    }

    public synchronized List<OwnerDriverView> listOwnerDrivers(UUID ownerId) {
        return ownerDriverLinks.values().stream()
                .filter(l -> l.ownerId().equals(ownerId))
                .map(l -> toOwnerDriverView(l, driversByUserId.get(l.driverUserId())))
                .toList();
    }

    public synchronized List<OwnerDriverView> listDriverInvitations(UUID driverUserId) {
        DriverProfile profile = driversByUserId.get(driverUserId);
        return ownerDriverLinks.values().stream()
                .filter(l -> l.driverUserId().equals(driverUserId))
                .map(l -> toOwnerDriverView(l, profile))
                .toList();
    }

    public synchronized OwnerDriverView acceptInvitation(UUID driverUserId, UUID linkId) {
        OwnerDriverLink link = ownerDriverLinks.get(linkId);
        if (link == null || !link.driverUserId().equals(driverUserId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "ERR-FLT-INVITATION_NOT_FOUND", "Driver invitation not found");
        }
        DriverProfile profile = driversByUserId.get(driverUserId);
        if (profile != null && profile.onTrip()) {
            throw new ApiException(HttpStatus.CONFLICT, "ERR-FLT-DRIVER_ON_TRIP",
                    "Cannot accept new owner link while driver is ON_TRIP");
        }
        OwnerDriverLink updated = new OwnerDriverLink(
                link.linkId(), link.ownerId(), link.ownerName(), link.driverUserId(),
                "ACTIVE", link.isSelfDriver(), link.invitedAt(), Instant.now());
        ownerDriverLinks.put(linkId, updated);
        return toOwnerDriverView(updated, profile);
    }

    public synchronized OwnerVehicleView linkDriverToVehicle(UUID ownerId, String ownerPhone, UUID vehicleId, UUID driverUserId) {
        VehicleRecord vehicle = requireOwnedVehicle(ownerId, ownerPhone, vehicleId);
        OwnerDriverLink odLink = findOwnerDriverLink(ownerId, driverUserId)
                .filter(l -> "ACTIVE".equals(l.status()))
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "ERR-FLT-DRIVER_NOT_ACTIVE",
                        "Driver must have an ACTIVE relationship with this owner before vehicle assignment"));

        DriverProfile driver = driversByUserId.get(odLink.driverUserId());
        if (driver == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "ERR-FLT-DRIVER_NOT_FOUND", "Driver profile not found");
        }
        if (driver.onTrip()) {
            throw new ApiException(HttpStatus.CONFLICT, "ERR-FLT-DRIVER_ON_TRIP", "Driver is currently ON_TRIP");
        }
        if (driver.licenseExpiry() != null && driver.licenseExpiry().isBefore(LocalDate.now())) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "ERR-FLT-DL_EXPIRED",
                    "Driver Driving Licence is expired");
        }

        boolean driverBusyElsewhere = vehicleDriverLinks.values().stream()
                .anyMatch(vdl -> vdl.driverUserId().equals(driverUserId)
                        && !vdl.vehicleId().equals(vehicleId)
                        && "ACTIVE".equals(vdl.status()));
        if (driverBusyElsewhere) {
            throw new ApiException(HttpStatus.CONFLICT, "ERR-FLT-DRIVER_ALREADY_ASSIGNED",
                    "Driver is already actively assigned to another vehicle");
        }

        vehicleDriverLinks.put(vehicleId, new VehicleDriverLink(
                UUID.randomUUID(), vehicleId, ownerId, driverUserId, "ACTIVE", Instant.now()));
        return toOwnerVehicleView(vehicle);
    }

    public synchronized AvailabilityResult toggleAvailability(
            UUID ownerId,
            String ownerPhone,
            UUID vehicleId,
            AvailabilityCommand cmd
    ) {
        VehicleRecord vehicle = requireOwnedVehicle(ownerId, ownerPhone, vehicleId);
        VehicleListing existing = listingsByVehicleId.get(vehicleId);

        if (!cmd.available()) {
            if (existing != null && "FTL".equals(existing.loadType())
                    && ("BOOKED".equals(existing.status()) || "ON_TRIP".equals(existing.status()))) {
                throw new ApiException(HttpStatus.CONFLICT, "ERR-FLT-VEHICLE_IN_USE",
                        "FTL vehicle cannot be made unavailable while BOOKED or ON_TRIP");
            }
            if (existing != null) {
                String nextStatus = "PTL".equals(existing.loadType()) ? "PAUSED" : "UNAVAILABLE";
                VehicleListing paused = new VehicleListing(
                        existing.listingId(), vehicleId, ownerId, vehicle.ownerName(),
                        vehicle.registrationNo(), vehicle.categoryCode(), vehicle.bodyTypeCode(),
                        existing.loadType(), existing.priceModel(), existing.priceAmount(),
                        existing.capacityKg(), existing.capacityM3(), existing.availableLocation(),
                        nextStatus, Instant.now());
                listingsByVehicleId.put(vehicleId, paused);
            }
            return new AvailabilityResult(true, "UNAVAILABLE", List.of(), toOwnerVehicleView(vehicle));
        }

        List<String> missing = evaluateSixPointRequirements(ownerId, vehicle, cmd);
        if (!missing.isEmpty()) {
            return new AvailabilityResult(false, "UNAVAILABLE", missing, toOwnerVehicleView(vehicle));
        }

        int capKg = cmd.capacityKg() != null && cmd.capacityKg() > 0 ? cmd.capacityKg() : vehicle.capacityKg();
        double capM3 = cmd.capacityM3() != null && cmd.capacityM3() > 0 ? cmd.capacityM3() : vehicle.capacityM3();
        UUID listingId = existing != null ? existing.listingId() : UUID.randomUUID();
        VehicleListing active = new VehicleListing(
                listingId, vehicleId, ownerId, vehicle.ownerName(),
                vehicle.registrationNo(), vehicle.categoryCode(), vehicle.bodyTypeCode(),
                cmd.loadType().trim().toUpperCase(), cmd.priceModel().trim().toUpperCase(),
                cmd.priceAmount(), capKg, capM3, cmd.availableLocation().trim(),
                "ACTIVE", Instant.now());
        listingsByVehicleId.put(vehicleId, active);
        return new AvailabilityResult(true, "AVAILABLE", List.of(), toOwnerVehicleView(vehicle));
    }

    public synchronized Optional<VehicleListing> findListingById(UUID listingId) {
        return listingsByVehicleId.values().stream()
                .filter(l -> l.listingId().equals(listingId))
                .findFirst();
    }

    public synchronized void markListingBookedOrReduceCapacity(UUID listingId, int bookedKg) {
        VehicleListing listing = findListingById(listingId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ERR-LST-NOT_FOUND", "Listing not found"));
        if (!"ACTIVE".equals(listing.status())) {
            throw new ApiException(HttpStatus.CONFLICT, "ERR-REQ-INVALID_STATE",
                    "Listing is no longer ACTIVE (status: " + listing.status() + ")");
        }
        if ("FTL".equals(listing.loadType())) {
            listingsByVehicleId.put(listing.vehicleId(), new VehicleListing(
                    listing.listingId(), listing.vehicleId(), listing.ownerId(), listing.ownerName(),
                    listing.registrationNo(), listing.categoryCode(), listing.bodyTypeCode(),
                    listing.loadType(), listing.priceModel(), listing.priceAmount(),
                    0, listing.capacityM3(), listing.availableLocation(),
                    "BOOKED", Instant.now()));
            return;
        }
        int remaining = Math.max(0, listing.capacityKg() - bookedKg);
        String nextStatus = remaining == 0 ? "BOOKED" : "ACTIVE";
        listingsByVehicleId.put(listing.vehicleId(), new VehicleListing(
                listing.listingId(), listing.vehicleId(), listing.ownerId(), listing.ownerName(),
                listing.registrationNo(), listing.categoryCode(), listing.bodyTypeCode(),
                listing.loadType(), listing.priceModel(), listing.priceAmount(),
                remaining, listing.capacityM3(), listing.availableLocation(),
                nextStatus, Instant.now()));
    }

    public synchronized List<PublicListingView> searchAvailableListings(String loadType, String city, Integer minCapacityKg) {
        return listingsByVehicleId.values().stream()
                .filter(l -> "ACTIVE".equals(l.status()))
                .filter(l -> loadType == null || loadType.isBlank() || l.loadType().equalsIgnoreCase(loadType.trim()))
                .filter(l -> city == null || city.isBlank()
                        || l.availableLocation().toLowerCase().contains(city.trim().toLowerCase()))
                .filter(l -> minCapacityKg == null || l.capacityKg() >= minCapacityKg)
                .map(l -> new PublicListingView(
                        l.listingId(),
                        l.vehicleId(),
                        maskRegistration(l.registrationNo()),
                        l.categoryCode(),
                        l.bodyTypeCode(),
                        l.loadType(),
                        l.priceModel(),
                        l.priceAmount(),
                        l.capacityKg(),
                        l.capacityM3(),
                        l.availableLocation(),
                        l.ownerName(),
                        l.updatedAt()
                ))
                .toList();
    }

    private List<String> evaluateSixPointRequirements(UUID ownerId, VehicleRecord vehicle, AvailabilityCommand cmd) {
        List<String> missing = new ArrayList<>();
        LocalDate today = LocalDate.now();

        // 1. 5 compliance documents APPROVED & non-expired
        List<String> docIssues = new ArrayList<>();
        for (String reqDoc : AdminGovernanceStore.REQUIRED_VEHICLE_DOCS) {
            ComplianceDoc found = vehicle.documents().stream()
                    .filter(d -> d.docType().equals(reqDoc))
                    .findFirst()
                    .orElse(null);
            if (found == null || !"APPROVED".equals(found.status()) || found.expiresAt().isBefore(today)) {
                docIssues.add(reqDoc);
            }
        }
        if (!docIssues.isEmpty()) {
            missing.add("Compliance documents must be APPROVED & non-expired: " + String.join(", ", docIssues));
        }

        // 2 & 3. Active Driver linked & Driver KYC APPROVED + valid DL
        VehicleDriverLink vdl = vehicleDriverLinks.get(vehicle.vehicleId());
        if (vdl == null || !"ACTIVE".equals(vdl.status()) || !vdl.ownerId().equals(ownerId)) {
            missing.add("An ACTIVE Driver must be linked to this vehicle");
        } else {
            DriverProfile driver = driversByUserId.get(vdl.driverUserId());
            if (driver == null) {
                missing.add("Linked Driver profile not found");
            } else {
                String kycStatus = resolveDriverKycStatus(driver);
                if (!"APPROVED".equals(kycStatus)) {
                    missing.add("Driver KYC must be APPROVED (current: " + kycStatus + ")");
                }
                if (driver.licenseExpiry() != null && driver.licenseExpiry().isBefore(today)) {
                    missing.add("Driver Driving Licence is expired");
                }
            }
        }

        // 4. Current vehicle location
        if (cmd.availableLocation() == null || cmd.availableLocation().isBlank()) {
            missing.add("Current vehicle location (availableLocation) is required");
        }

        // 5. FTL / PTL selection
        if (cmd.loadType() == null || (!"FTL".equalsIgnoreCase(cmd.loadType().trim())
                && !"PTL".equalsIgnoreCase(cmd.loadType().trim()))) {
            missing.add("Load type (FTL or PTL) must be selected");
        }

        // 6. Freight rate & capacity
        if (cmd.priceModel() == null || cmd.priceModel().isBlank()
                || cmd.priceAmount() == null || cmd.priceAmount().compareTo(BigDecimal.ZERO) <= 0) {
            missing.add("Valid freight rate (priceModel and positive priceAmount) is required");
        }
        int effectiveCapKg = cmd.capacityKg() != null ? cmd.capacityKg() : vehicle.capacityKg();
        if (effectiveCapKg <= 0) {
            missing.add("Positive vehicle capacity (capacityKg) is required");
        }

        return missing;
    }

    private String resolveDriverKycStatus(DriverProfile driver) {
        return adminStore.listDrivers().stream()
                .filter(d -> d.phone().equals(driver.phone()))
                .map(DriverKyc::kycStatus)
                .findFirst()
                .orElse(driver.kycStatus());
    }

    private DriverProfile ensureDriverProfile(
            UUID userId,
            String fullName,
            String phone,
            String licenseNumber,
            LocalDate licenseExpiry,
            Instant now
    ) {
        return driversByUserId.compute(userId, (id, existing) -> {
            String kyc = adminStore.listDrivers().stream()
                    .filter(d -> d.phone().equals(phone))
                    .map(DriverKyc::kycStatus)
                    .findFirst()
                    .orElse(existing != null ? existing.kycStatus() : "PENDING");
            if (existing != null) {
                return new DriverProfile(
                        id,
                        fullName != null ? fullName : existing.fullName(),
                        phone,
                        licenseNumber != null && !licenseNumber.isBlank() ? licenseNumber.trim() : existing.licenseNumber(),
                        licenseExpiry != null ? licenseExpiry : existing.licenseExpiry(),
                        kyc,
                        existing.onTrip(),
                        existing.createdAt()
                );
            }
            return new DriverProfile(
                    id,
                    fullName,
                    phone,
                    licenseNumber != null ? licenseNumber.trim() : null,
                    licenseExpiry,
                    kyc,
                    false,
                    now
            );
        });
    }

    private Optional<OwnerDriverLink> findOwnerDriverLink(UUID ownerId, UUID driverUserId) {
        return ownerDriverLinks.values().stream()
                .filter(l -> l.ownerId().equals(ownerId) && l.driverUserId().equals(driverUserId))
                .findFirst();
    }

    private VehicleRecord requireOwnedVehicle(UUID ownerId, String ownerPhone, UUID vehicleId) {
        VehicleRecord vehicle = adminStore.listVehicles().stream()
                .filter(v -> v.vehicleId().equals(vehicleId))
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ERR-FLT-VEHICLE_NOT_FOUND", "Vehicle not found"));
        if (!isOwnedBy(vehicle, ownerId, ownerPhone)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ERR-ACCESS-NOT_OWNER", "You do not own this vehicle");
        }
        return vehicle;
    }

    private boolean isOwnedBy(VehicleRecord v, UUID ownerId, String ownerPhone) {
        if (v.ownerId() != null && v.ownerId().equals(ownerId)) {
            return true;
        }
        return ownerPhone != null && !ownerPhone.isBlank() && ownerPhone.equals(v.ownerPhone());
    }

    private OwnerVehicleView toOwnerVehicleView(VehicleRecord v) {
        VehicleDriverLink vdl = vehicleDriverLinks.get(v.vehicleId());
        DriverProfile driver = vdl != null ? driversByUserId.get(vdl.driverUserId()) : null;
        VehicleListing listing = listingsByVehicleId.get(v.vehicleId());
        String availabilityStatus = listing != null && "ACTIVE".equals(listing.status()) ? "AVAILABLE"
                : (listing != null && "PAUSED".equals(listing.status()) ? "PAUSED" : v.status());
        return new OwnerVehicleView(
                v.vehicleId(),
                v.registrationNo(),
                v.categoryCode(),
                v.bodyTypeCode(),
                v.capacityKg(),
                v.capacityM3(),
                availabilityStatus,
                v.isVerified(),
                v.documents(),
                driver != null ? driver.userId() : null,
                driver != null ? driver.fullName() : null,
                driver != null ? resolveDriverKycStatus(driver) : null,
                listing != null ? listing.loadType() : null,
                listing != null ? listing.priceModel() : null,
                listing != null ? listing.priceAmount() : null,
                listing != null ? listing.availableLocation() : null
        );
    }

    private OwnerDriverView toOwnerDriverView(OwnerDriverLink link, DriverProfile profile) {
        return new OwnerDriverView(
                link.linkId(),
                link.ownerId(),
                link.ownerName(),
                link.driverUserId(),
                profile != null ? profile.fullName() : "Driver",
                profile != null ? profile.phone() : null,
                profile != null ? profile.licenseNumber() : null,
                profile != null ? profile.licenseExpiry() : null,
                profile != null ? resolveDriverKycStatus(profile) : "PENDING",
                link.status(),
                link.isSelfDriver(),
                link.invitedAt(),
                link.acceptedAt()
        );
    }

    public static String maskRegistration(String regNo) {
        if (regNo == null || regNo.length() < 4) {
            return "****";
        }
        String prefix = regNo.substring(0, Math.min(4, regNo.length()));
        String suffix = regNo.substring(regNo.length() - 2);
        return prefix + " ** **" + suffix;
    }

    public record InviteDriverCommand(
            String fullName,
            String phone,
            String licenseNumber,
            LocalDate licenseExpiry,
            boolean selfDriver
    ) {}

    public record AvailabilityCommand(
            boolean available,
            String loadType,
            String priceModel,
            BigDecimal priceAmount,
            Integer capacityKg,
            Double capacityM3,
            String availableLocation
    ) {}

    public record DriverProfile(
            UUID userId,
            String fullName,
            String phone,
            String licenseNumber,
            LocalDate licenseExpiry,
            String kycStatus,
            boolean onTrip,
            Instant createdAt
    ) {}

    public record OwnerDriverLink(
            UUID linkId,
            UUID ownerId,
            String ownerName,
            UUID driverUserId,
            String status,
            boolean isSelfDriver,
            Instant invitedAt,
            Instant acceptedAt
    ) {}

    public record VehicleDriverLink(
            UUID linkId,
            UUID vehicleId,
            UUID ownerId,
            UUID driverUserId,
            String status,
            Instant linkedAt
    ) {}

    public record VehicleListing(
            UUID listingId,
            UUID vehicleId,
            UUID ownerId,
            String ownerName,
            String registrationNo,
            String categoryCode,
            String bodyTypeCode,
            String loadType,
            String priceModel,
            BigDecimal priceAmount,
            int capacityKg,
            double capacityM3,
            String availableLocation,
            String status,
            Instant updatedAt
    ) {}

    public record OwnerVehicleView(
            UUID vehicleId,
            String registrationNo,
            String categoryCode,
            String bodyTypeCode,
            int capacityKg,
            double capacityM3,
            String status,
            boolean isVerified,
            List<ComplianceDoc> documents,
            UUID assignedDriverId,
            String assignedDriverName,
            String assignedDriverKycStatus,
            String loadType,
            String priceModel,
            BigDecimal priceAmount,
            String availableLocation
    ) {}

    public record OwnerDriverView(
            UUID linkId,
            UUID ownerId,
            String ownerName,
            UUID driverUserId,
            String fullName,
            String phone,
            String licenseNumber,
            LocalDate licenseExpiry,
            String kycStatus,
            String relationshipStatus,
            boolean isSelfDriver,
            Instant invitedAt,
            Instant acceptedAt
    ) {}

    public record AvailabilityResult(
            boolean updated,
            String status,
            List<String> missingRequirements,
            OwnerVehicleView vehicle
    ) {}

    public record PublicListingView(
            UUID listingId,
            UUID vehicleId,
            String maskedRegistrationNo,
            String categoryCode,
            String bodyTypeCode,
            String loadType,
            String priceModel,
            BigDecimal priceAmount,
            int capacityKg,
            double capacityM3,
            String availableLocation,
            String ownerName,
            Instant updatedAt
    ) {}
}
