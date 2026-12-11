package com.transtrack.core.admin;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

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
    public List<AdminGovernanceStore.VehicleApproval> vehicles() {
        return store.listVehicles();
    }

    @PostMapping("/kyc/vehicles/{id}/decision")
    @PreAuthorize("hasAnyRole('ADMIN_SUPER','ADMIN_OPS')")
    public AdminGovernanceStore.VehicleApproval decideVehicle(
            @PathVariable UUID id,
            @RequestBody DecisionPayload body,
            Authentication auth
    ) {
        return store.decideVehicle(id, body.approved(), body.reason(), actorName(auth));
    }

    @GetMapping("/drivers")
    public List<AdminGovernanceStore.DriverKyc> drivers() {
        return store.listDrivers();
    }

    @PostMapping("/kyc/drivers/{id}/decision")
    @PreAuthorize("hasAnyRole('ADMIN_SUPER','ADMIN_OPS')")
    public AdminGovernanceStore.DriverKyc decideDriver(
            @PathVariable UUID id,
            @RequestBody DecisionPayload body,
            Authentication auth
    ) {
        return store.decideDriver(id, body.approved(), body.reason(), actorName(auth));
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

    public record DecisionPayload(boolean approved, String reason) {}
    public record MasterPayload(@NotBlank String code, @NotBlank String label) {}
    public record ConfigPayload(int value) {}
}
