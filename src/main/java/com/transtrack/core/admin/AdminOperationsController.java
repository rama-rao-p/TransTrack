package com.transtrack.core.admin;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminOperationsController {

    private final AdminGovernanceStore store;

    public AdminOperationsController(AdminGovernanceStore store) {
        this.store = store;
    }

    @GetMapping("/vehicles")
    @PreAuthorize("hasAnyRole('ADMIN_SUPER','ADMIN_OPS')")
    public List<AdminGovernanceStore.VehicleRecord> vehicles() {
        return store.listVehicles();
    }

    @PostMapping("/ops/vehicles")
    @PreAuthorize("hasRole('ADMIN_OPS')")
    public ResponseEntity<AdminGovernanceStore.VehicleRecord> registerVehicle(
            @Valid @RequestBody RegisterVehiclePayload body,
            Authentication auth
    ) {
        List<AdminGovernanceStore.DocInput> docs = body.documents().stream()
                .map(d -> new AdminGovernanceStore.DocInput(d.docType(), d.docNumber(), d.expiresAt()))
                .toList();
        AdminGovernanceStore.VehicleRecord created = store.registerVehicleByOps(
                new AdminGovernanceStore.RegisterVehicleCommand(
                        body.ownerId(),
                        body.ownerName(),
                        body.ownerPhone(),
                        body.registrationNo(),
                        body.categoryCode(),
                        body.bodyTypeCode(),
                        body.capacityKg(),
                        body.capacityM3(),
                        body.homeBaseLat(),
                        body.homeBaseLng(),
                        docs
                ),
                actorName(auth)
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/ops/vehicles/{id}/renew-doc")
    @PreAuthorize("hasRole('ADMIN_OPS')")
    public AdminGovernanceStore.VehicleRecord renewVehicleDoc(
            @PathVariable UUID id,
            @Valid @RequestBody DocPayload body,
            Authentication auth
    ) {
        return store.renewVehicleDocument(
                id,
                new AdminGovernanceStore.DocInput(body.docType(), body.docNumber(), body.expiresAt()),
                actorName(auth)
        );
    }

    @GetMapping("/drivers")
    @PreAuthorize("hasAnyRole('ADMIN_SUPER','ADMIN_OPS')")
    public List<AdminGovernanceStore.DriverKyc> drivers() {
        return store.listDrivers();
    }

    @PostMapping("/ops/kyc/drivers/{id}/decision")
    @PreAuthorize("hasRole('ADMIN_OPS')")
    public AdminGovernanceStore.DriverKyc decideDriver(
            @PathVariable UUID id,
            @RequestBody DecisionPayload body,
            Authentication auth
    ) {
        return store.decideDriverByOps(id, body.approved(), body.reason(), actorName(auth));
    }

    @PostMapping("/drivers/{id}/suspend")
    @PreAuthorize("hasAnyRole('ADMIN_SUPER','ADMIN_OPS')")
    public AdminGovernanceStore.DriverKyc suspendDriver(
            @PathVariable UUID id,
            @RequestBody SuspendPayload body,
            Authentication auth
    ) {
        return store.suspendDriver(id, body.reason(), actorName(auth));
    }

    @GetMapping("/master-data")
    public AdminGovernanceStore.MasterDataSnapshot masterData() {
        return store.getMasterData();
    }

    @PostMapping("/master-data/vehicle-categories")
    @PreAuthorize("hasAnyRole('ADMIN_SUPER','ADMIN_OPS')")
    public ResponseEntity<AdminGovernanceStore.MasterItem> createCategory(
            @Valid @RequestBody MasterPayload body,
            Authentication auth
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(store.addCategory(body.code(), body.label(), actorName(auth)));
    }

    @PostMapping("/master-data/body-types")
    @PreAuthorize("hasAnyRole('ADMIN_SUPER','ADMIN_OPS')")
    public ResponseEntity<AdminGovernanceStore.MasterItem> createBodyType(
            @Valid @RequestBody MasterPayload body,
            Authentication auth
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(store.addBodyType(body.code(), body.label(), actorName(auth)));
    }

    @PostMapping("/master-data/materials")
    @PreAuthorize("hasAnyRole('ADMIN_SUPER','ADMIN_OPS')")
    public ResponseEntity<AdminGovernanceStore.MasterItem> createMaterial(
            @Valid @RequestBody MasterPayload body,
            Authentication auth
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(store.addMaterial(body.code(), body.label(), actorName(auth)));
    }

    @PutMapping("/master-data/configs/{key}")
    @PreAuthorize("hasRole('ADMIN_SUPER')")
    public AdminGovernanceStore.ConfigEntry updateConfig(
            @PathVariable String key,
            @RequestBody ConfigPayload body,
            Authentication auth
    ) {
        return store.updateConfig(key, body.value(), actorName(auth));
    }

    @GetMapping("/audit-logs")
    public List<AdminGovernanceStore.AuditEntry> auditLogs() {
        return store.listAuditLogs();
    }

    private String actorName(Authentication auth) {
        return auth != null && auth.getPrincipal() != null ? auth.getPrincipal().toString() : "admin";
    }

    public record DocPayload(@NotBlank String docType, @NotBlank String docNumber, LocalDate expiresAt) {}

    public record RegisterVehiclePayload(
            UUID ownerId,
            @NotBlank String ownerName,
            @NotBlank String ownerPhone,
            @NotBlank String registrationNo,
            @NotBlank String categoryCode,
            @NotBlank String bodyTypeCode,
            int capacityKg,
            double capacityM3,
            double homeBaseLat,
            double homeBaseLng,
            @NotEmpty List<DocPayload> documents
    ) {}

    public record DecisionPayload(boolean approved, String reason) {}
    public record SuspendPayload(String reason) {}
    public record MasterPayload(@NotBlank String code, @NotBlank String label) {}
    public record ConfigPayload(int value) {}
}
