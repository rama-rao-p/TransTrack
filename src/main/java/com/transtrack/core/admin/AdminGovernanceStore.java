package com.transtrack.core.admin;

import com.transtrack.core.shared.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Governance store enforcing ADMIN_OPS vehicle onboarding (UNAVAILABLE + 5 compliance docs),
 * SARATHI-fallback Driver DL verification, compliance suspension, Master Data, and Audit logs.
 */
@Service
public class AdminGovernanceStore {

    public static final List<String> REQUIRED_VEHICLE_DOCS = List.of(
            "RC_BOOK", "INSURANCE", "PERMIT", "FITNESS", "PUC"
    );
    private static final Set<String> REQUIRED_DOC_SET = Set.copyOf(REQUIRED_VEHICLE_DOCS);

    private final Map<UUID, VehicleRecord> vehicles = new ConcurrentHashMap<>();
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
        LocalDate today = LocalDate.now();
        configs.put("CFG01_RESPONSE_DEADLINE_MIN", new ConfigEntry("CFG01_RESPONSE_DEADLINE_MIN", 15, "Booking request owner response window (minutes)", now));
        configs.put("HOLD_DURATION_MIN", new ConfigEntry("HOLD_DURATION_MIN", 30, "Owner 30-min Hold ('Will Be Back Soon') duration", now));
        configs.put("DEFAULT_GEOFENCE_RADIUS_M", new ConfigEntry("DEFAULT_GEOFENCE_RADIUS_M", 200, "Default pickup/delivery geofence radius (meters)", now));

        UUID v1 = UUID.randomUUID();
        vehicles.put(v1, new VehicleRecord(
                v1, UUID.randomUUID(), "Suresh Reddy", "9845011223", "KA01AB4521",
                "HCV_14_WHEEL", "CLOSED_CONTAINER", 18000, 42.5, 12.9716, 77.5946,
                "UNAVAILABLE", true,
                List.of(
                        new ComplianceDoc("RC_BOOK", "RC-KA01-4521", today.plusYears(5), "APPROVED"),
                        new ComplianceDoc("INSURANCE", "INS-998120", today.plusMonths(9), "APPROVED"),
                        new ComplianceDoc("PERMIT", "PRM-NP-4412", today.plusYears(2), "APPROVED"),
                        new ComplianceDoc("FITNESS", "FIT-77210", today.plusMonths(11), "APPROVED"),
                        new ComplianceDoc("PUC", "PUC-33109", today.plusMonths(5), "APPROVED")
                ),
                now
        ));

        UUID v2 = UUID.randomUUID();
        vehicles.put(v2, new VehicleRecord(
                v2, UUID.randomUUID(), "Mahesh Transport", "9848022334", "AP09CD8899",
                "MCV_6_WHEEL", "OPEN_BODY", 9000, 24.0, 16.3067, 80.4365,
                "UNAVAILABLE", false,
                List.of(
                        new ComplianceDoc("RC_BOOK", "RC-AP09-8899", today.plusYears(4), "APPROVED"),
                        new ComplianceDoc("INSURANCE", "INS-110244", today.minusDays(5), "EXPIRED"),
                        new ComplianceDoc("PERMIT", "PRM-AP-8821", today.plusYears(1), "APPROVED"),
                        new ComplianceDoc("FITNESS", "FIT-55401", today.plusMonths(8), "APPROVED"),
                        new ComplianceDoc("PUC", "PUC-90112", today.plusMonths(4), "APPROVED")
                ),
                now
        ));

        UUID d1 = UUID.randomUUID();
        drivers.put(d1, new DriverKyc(
                d1, "Venkatesh Rao", "9845099887", "KA0120200045678", today.plusYears(3),
                "Suresh Reddy", "ADMIN_OPS", "PENDING", null, now
        ));
        UUID d2 = UUID.randomUUID();
        drivers.put(d2, new DriverKyc(
                d2, "Ramesh Naik", "9849077665", "AP0920190011223", today.plusYears(2),
                "Mahesh Transport", "SARATHI", "APPROVED", null, now
        ));
    }

    public List<VehicleRecord> listVehicles() {
        return new ArrayList<>(vehicles.values());
    }

    public VehicleRecord registerVehicleByOps(RegisterVehicleCommand cmd, String actor) {
        String regNo = cmd.registrationNo().trim().toUpperCase().replaceAll("\\s+", "");
        if (!regNo.matches("^[A-Z0-9]{6,15}$")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ERR-VALIDATION", "Invalid vehicle registration number");
        }
        boolean duplicateReg = vehicles.values().stream()
                .anyMatch(v -> v.registrationNo().equalsIgnoreCase(regNo));
        if (duplicateReg) {
            throw new ApiException(HttpStatus.CONFLICT, "ERR-FLT-REG_NO_EXISTS",
                    "Vehicle registration number already exists: " + regNo);
        }
        if (cmd.capacityKg() <= 0 || cmd.capacityM3() <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ERR-VALIDATION", "Capacity (kg and m3) must be positive");
        }
        if (cmd.documents() == null || cmd.documents().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ERR-VALIDATION",
                    "All 5 compliance documents (RC_BOOK, INSURANCE, PERMIT, FITNESS, PUC) are required");
        }

        LocalDate today = LocalDate.now();
        Map<String, ComplianceDoc> byType = new LinkedHashMap<>();
        for (DocInput input : cmd.documents()) {
            String type = input.docType() == null ? "" : input.docType().trim().toUpperCase();
            if (!REQUIRED_DOC_SET.contains(type)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "ERR-VALIDATION", "Unsupported document type: " + type);
            }
            if (input.docNumber() == null || input.docNumber().isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "ERR-VALIDATION", "Missing document number for " + type);
            }
            if (input.expiresAt() == null || input.expiresAt().isBefore(today)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "ERR-VALIDATION",
                        type + " expiry date must be today or in the future");
            }
            byType.put(type, new ComplianceDoc(type, input.docNumber().trim(), input.expiresAt(), "APPROVED"));
        }

        for (String reqType : REQUIRED_VEHICLE_DOCS) {
            if (!byType.containsKey(reqType)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "ERR-VALIDATION",
                        "Missing mandatory compliance document: " + reqType);
            }
        }

        List<ComplianceDoc> orderedDocs = REQUIRED_VEHICLE_DOCS.stream().map(byType::get).toList();
        UUID vehicleId = UUID.randomUUID();
        VehicleRecord created = new VehicleRecord(
                vehicleId,
                cmd.ownerId() != null ? cmd.ownerId() : UUID.randomUUID(),
                cmd.ownerName().trim(),
                cmd.ownerPhone().trim(),
                regNo,
                cmd.categoryCode().trim(),
                cmd.bodyTypeCode().trim(),
                cmd.capacityKg(),
                cmd.capacityM3(),
                cmd.homeBaseLat(),
                cmd.homeBaseLng(),
                "UNAVAILABLE",
                true,
                orderedDocs,
                Instant.now()
        );
        vehicles.put(vehicleId, created);
        recordAudit(actor, "OPS_VEHICLE_ONBOARDED", regNo + " (Owner: " + created.ownerName() + ", Status: UNAVAILABLE)");
        return created;
    }

    public VehicleRecord renewVehicleDocument(UUID vehicleId, DocInput input, String actor) {
        VehicleRecord current = vehicles.get(vehicleId);
        if (current == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "ERR-FLT-VEHICLE_NOT_FOUND", "Vehicle not found");
        }
        String type = input.docType() == null ? "" : input.docType().trim().toUpperCase();
        if (!REQUIRED_DOC_SET.contains(type)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ERR-VALIDATION", "Invalid compliance document type");
        }
        if (input.docNumber() == null || input.docNumber().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ERR-VALIDATION", "Document number is required");
        }
        LocalDate today = LocalDate.now();
        if (input.expiresAt() == null || input.expiresAt().isBefore(today)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ERR-VALIDATION", "Renewed expiry date must be valid");
        }

        List<ComplianceDoc> updatedDocs = current.documents().stream()
                .map(d -> d.docType().equals(type)
                        ? new ComplianceDoc(type, input.docNumber().trim(), input.expiresAt(), "APPROVED")
                        : d)
                .toList();
        boolean allValid = updatedDocs.size() == REQUIRED_VEHICLE_DOCS.size()
                && updatedDocs.stream().allMatch(d -> "APPROVED".equals(d.status()) && !d.expiresAt().isBefore(today));

        VehicleRecord updated = new VehicleRecord(
                current.vehicleId(), current.ownerId(), current.ownerName(), current.ownerPhone(),
                current.registrationNo(), current.categoryCode(), current.bodyTypeCode(),
                current.capacityKg(), current.capacityM3(), current.homeBaseLat(), current.homeBaseLng(),
                current.status(), allValid, updatedDocs, Instant.now()
        );
        vehicles.put(vehicleId, updated);
        recordAudit(actor, "OPS_VEHICLE_DOC_RENEWED", current.registrationNo() + " [" + type + "]");
        return updated;
    }

    public List<DriverKyc> listDrivers() {
        return new ArrayList<>(drivers.values());
    }

    public DriverKyc decideDriverByOps(UUID driverId, boolean approved, String reason, String actor) {
        DriverKyc current = drivers.get(driverId);
        if (current == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "ERR-FLT-DRIVER_NOT_FOUND", "Driver not found");
        }
        if (approved && (current.licenseExpiry() == null || current.licenseExpiry().isBefore(LocalDate.now()))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ERR-KYC-DL_EXPIRED",
                    "Cannot approve driver with expired driving license");
        }
        if (!approved && (reason == null || reason.isBlank())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ERR-VALIDATION", "Rejection reason is required");
        }
        DriverKyc updated = new DriverKyc(
                current.driverId(), current.fullName(), current.phone(), current.licenseNumber(),
                current.licenseExpiry(), current.ownerName(), "ADMIN_OPS",
                approved ? "APPROVED" : "REJECTED",
                approved ? null : reason.trim(), Instant.now()
        );
        drivers.put(driverId, updated);
        recordAudit(actor, approved ? "OPS_DRIVER_DL_APPROVED" : "OPS_DRIVER_DL_REJECTED",
                current.fullName() + " [" + current.licenseNumber() + "]");
        return updated;
    }

    public DriverKyc suspendDriver(UUID driverId, String reason, String actor) {
        DriverKyc current = drivers.get(driverId);
        if (current == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "ERR-FLT-DRIVER_NOT_FOUND", "Driver not found");
        }
        if (reason == null || reason.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ERR-VALIDATION", "Suspension reason is required");
        }
        DriverKyc updated = new DriverKyc(
                current.driverId(), current.fullName(), current.phone(), current.licenseNumber(),
                current.licenseExpiry(), current.ownerName(), current.verificationSource(),
                "SUSPENDED", reason.trim(), Instant.now()
        );
        drivers.put(driverId, updated);
        recordAudit(actor, "DRIVER_SUSPENDED", current.fullName() + " (" + reason.trim() + ")");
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

    public record ComplianceDoc(String docType, String docNumber, LocalDate expiresAt, String status) {}

    public record DocInput(String docType, String docNumber, LocalDate expiresAt) {}

    public record RegisterVehicleCommand(
            UUID ownerId,
            String ownerName,
            String ownerPhone,
            String registrationNo,
            String categoryCode,
            String bodyTypeCode,
            int capacityKg,
            double capacityM3,
            double homeBaseLat,
            double homeBaseLng,
            List<DocInput> documents
    ) {}

    public record VehicleRecord(
            UUID vehicleId,
            UUID ownerId,
            String ownerName,
            String ownerPhone,
            String registrationNo,
            String categoryCode,
            String bodyTypeCode,
            int capacityKg,
            double capacityM3,
            double homeBaseLat,
            double homeBaseLng,
            String status,
            boolean isVerified,
            List<ComplianceDoc> documents,
            Instant updatedAt
    ) {}

    public record DriverKyc(
            UUID driverId,
            String fullName,
            String phone,
            String licenseNumber,
            LocalDate licenseExpiry,
            String ownerName,
            String verificationSource,
            String kycStatus,
            String statusReason,
            Instant updatedAt
    ) {}

    public record MasterItem(String code, String label, boolean isActive) {}

    public record ConfigEntry(String key, int value, String description, Instant updatedAt) {}

    public record MasterDataSnapshot(
            List<MasterItem> vehicleCategories,
            List<MasterItem> bodyTypes,
            List<MasterItem> cargoMaterials,
            List<String> podRemarkCodes,
            List<ConfigEntry> configs
    ) {}

    public record AuditEntry(UUID id, String actor, String action, String target, Instant timestamp) {}
}
