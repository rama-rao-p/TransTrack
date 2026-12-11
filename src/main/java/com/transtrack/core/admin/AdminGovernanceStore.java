package com.transtrack.core.admin;

import com.transtrack.core.shared.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Stores and manages Vehicle KYC approvals, Driver KYC approvals, Master Data, Platform Configs, and Audit logs.
 */
@Service
public class AdminGovernanceStore {

    private final Map<UUID, VehicleApproval> vehicles = new ConcurrentHashMap<>();
    private final Map<UUID, DriverKyc> drivers = new ConcurrentHashMap<>();
    private final List<MasterItem> vehicleCategories = new CopyOnWriteArrayList<>();
    private final List<MasterItem> bodyTypes = new CopyOnWriteArrayList<>();
    private final List<MasterItem> cargoMaterials = new CopyOnWriteArrayList<>();
    private final Map<String, ConfigEntry> configs = new ConcurrentHashMap<>();
    private final List<AuditEntry> auditLogs = new CopyOnWriteArrayList<>();

    public AdminGovernanceStore() {
        seedDefaults();
    }

    private void seedDefaults() {
        vehicleCategories.add(new MasterItem("HCV_14_WHEEL", "14-Wheel Heavy Commercial", true));
        vehicleCategories.add(new MasterItem("MCV_6_WHEEL", "6-Wheel Medium Commercial", true));
        vehicleCategories.add(new MasterItem("LCV_PICKUP", "Light Commercial Pickup", true));

        bodyTypes.add(new MasterItem("CLOSED_CONTAINER", "Closed Container", true));
        bodyTypes.add(new MasterItem("OPEN_BODY", "Open Body", true));
        bodyTypes.add(new MasterItem("FLATBED", "Flatbed Trailer", true));

        cargoMaterials.add(new MasterItem("FMCG", "Fast-Moving Consumer Goods", true));
        cargoMaterials.add(new MasterItem("STEEL_COILS", "Steel Coils", true));
        cargoMaterials.add(new MasterItem("PERISHABLE", "Perishable Cold Chain", true));

        Instant now = Instant.now();
        configs.put("CFG01_RESPONSE_DEADLINE_MIN", new ConfigEntry("CFG01_RESPONSE_DEADLINE_MIN", 15, "Booking request owner response window (minutes)", now));
        configs.put("HOLD_DURATION_MIN", new ConfigEntry("HOLD_DURATION_MIN", 30, "Owner 30-min Hold ('Will Be Back Soon') duration", now));
        configs.put("DEFAULT_GEOFENCE_RADIUS_M", new ConfigEntry("DEFAULT_GEOFENCE_RADIUS_M", 200, "Default pickup/delivery geofence radius (meters)", now));

        UUID v1 = UUID.randomUUID();
        vehicles.put(v1, new VehicleApproval(
                v1, "KA01AB4521", "Suresh Reddy", "9845011223",
                "HCV_14_WHEEL", "CLOSED_CONTAINER", 18000,
                List.of("RC_BOOK", "INSURANCE", "PERMIT"), false, "PENDING", null, now
        ));
        UUID v2 = UUID.randomUUID();
        vehicles.put(v2, new VehicleApproval(
                v2, "AP09CD8899", "Mahesh Transport", "9848022334",
                "MCV_6_WHEEL", "OPEN_BODY", 9000,
                List.of("RC_BOOK", "INSURANCE"), false, "PENDING", null, now
        ));

        UUID d1 = UUID.randomUUID();
        drivers.put(d1, new DriverKyc(
                d1, "Venkatesh Rao", "9845099887", "KA0120200045678",
                "Suresh Reddy", List.of("DRIVING_LICENSE", "AADHAAR"), "PENDING", null, now
        ));
        UUID d2 = UUID.randomUUID();
        drivers.put(d2, new DriverKyc(
                d2, "Ramesh Naik", "9849077665", "AP0920190011223",
                "Mahesh Transport", List.of("DRIVING_LICENSE", "PAN"), "PENDING", null, now
        ));
    }

    public List<VehicleApproval> listVehicles() {
        return new ArrayList<>(vehicles.values());
    }

    public VehicleApproval decideVehicle(UUID vehicleId, boolean approved, String reason, String actor) {
        VehicleApproval current = vehicles.get(vehicleId);
        if (current == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "ERR-FLT-VEHICLE_NOT_FOUND", "Vehicle not found");
        }
        if (!approved && (reason == null || reason.isBlank())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ERR-VALIDATION", "Rejection reason is required");
        }
        VehicleApproval updated = new VehicleApproval(
                current.vehicleId(), current.registrationNo(), current.ownerName(), current.ownerPhone(),
                current.categoryCode(), current.bodyTypeCode(), current.capacityKg(), current.documents(),
                approved, approved ? "VERIFIED" : "REJECTED", approved ? null : reason.trim(), Instant.now()
        );
        vehicles.put(vehicleId, updated);
        recordAudit(actor, approved ? "VEHICLE_APPROVED" : "VEHICLE_REJECTED",
                current.registrationNo() + (approved ? "" : " (" + reason.trim() + ")"));
        return updated;
    }

    public List<DriverKyc> listDrivers() {
        return new ArrayList<>(drivers.values());
    }

    public DriverKyc decideDriver(UUID driverId, boolean approved, String reason, String actor) {
        DriverKyc current = drivers.get(driverId);
        if (current == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "ERR-FLT-DRIVER_NOT_FOUND", "Driver not found");
        }
        if (!approved && (reason == null || reason.isBlank())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ERR-VALIDATION", "Rejection reason is required");
        }
        DriverKyc updated = new DriverKyc(
                current.driverId(), current.fullName(), current.phone(), current.licenseNumber(),
                current.ownerName(), current.documents(), approved ? "VERIFIED" : "REJECTED",
                approved ? null : reason.trim(), Instant.now()
        );
        drivers.put(driverId, updated);
        recordAudit(actor, approved ? "DRIVER_VERIFIED" : "DRIVER_REJECTED",
                current.fullName() + " [" + current.licenseNumber() + "]");
        return updated;
    }

    public MasterDataSnapshot getMasterData() {
        return new MasterDataSnapshot(
                List.copyOf(vehicleCategories),
                List.copyOf(bodyTypes),
                List.copyOf(cargoMaterials),
                List.of("OK", "DAMAGED", "SHORT", "WET", "TAMPERED"),
                new ArrayList<>(configs.values())
        );
    }

    public MasterItem addCategory(String code, String label, String actor) {
        MasterItem item = addMasterItem(vehicleCategories, code, label);
        recordAudit(actor, "CATEGORY_ADDED", item.code());
        return item;
    }

    public MasterItem addBodyType(String code, String label, String actor) {
        MasterItem item = addMasterItem(bodyTypes, code, label);
        recordAudit(actor, "BODY_TYPE_ADDED", item.code());
        return item;
    }

    public MasterItem addMaterial(String code, String label, String actor) {
        MasterItem item = addMasterItem(cargoMaterials, code, label);
        recordAudit(actor, "MATERIAL_ADDED", item.code());
        return item;
    }

    public ConfigEntry updateConfig(String key, int value, String actor) {
        if (value <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ERR-VALIDATION", "Config value must be positive");
        }
        ConfigEntry existing = configs.get(key);
        if (existing == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "ERR-MD-CONFIG_NOT_FOUND", "Config key not found");
        }
        ConfigEntry updated = new ConfigEntry(key, value, existing.description(), Instant.now());
        configs.put(key, updated);
        recordAudit(actor, "CONFIG_UPDATED", key + " = " + value);
        return updated;
    }

    public List<AuditEntry> listAuditLogs() {
        List<AuditEntry> copy = new ArrayList<>(auditLogs);
        Collections.reverse(copy);
        return copy;
    }

    public void recordAudit(String actor, String action, String target) {
        auditLogs.add(new AuditEntry(UUID.randomUUID(), actor, action, target, Instant.now()));
    }

    private MasterItem addMasterItem(List<MasterItem> list, String rawCode, String rawLabel) {
        String code = rawCode.trim().toUpperCase();
        if (!code.matches("^[A-Z0-9_]{2,40}$")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ERR-VALIDATION",
                    "Code must be 2-40 uppercase alphanumeric/underscore characters");
        }
        boolean exists = list.stream().anyMatch(item -> item.code().equals(code));
        if (exists) {
            throw new ApiException(HttpStatus.CONFLICT, "ERR-MD-DUPLICATE_CODE", "Code already exists: " + code);
        }
        MasterItem item = new MasterItem(code, rawLabel.trim(), true);
        list.add(item);
        return item;
    }

    public record VehicleApproval(
            UUID vehicleId,
            String registrationNo,
            String ownerName,
            String ownerPhone,
            String categoryCode,
            String bodyTypeCode,
            int capacityKg,
            List<String> documents,
            boolean isVerified,
            String status,
            String rejectionReason,
            Instant updatedAt
    ) {
    }

    public record DriverKyc(
            UUID driverId,
            String fullName,
            String phone,
            String licenseNumber,
            String ownerName,
            List<String> documents,
            String kycStatus,
            String rejectionReason,
            Instant updatedAt
    ) {
    }

    public record MasterItem(String code, String label, boolean isActive) {
    }

    public record ConfigEntry(String key, int value, String description, Instant updatedAt) {
    }

    public record MasterDataSnapshot(
            List<MasterItem> vehicleCategories,
            List<MasterItem> bodyTypes,
            List<MasterItem> cargoMaterials,
            List<String> podRemarkCodes,
            List<ConfigEntry> configs
    ) {
    }

    public record AuditEntry(UUID id, String actor, String action, String target, Instant timestamp) {
    }
}
