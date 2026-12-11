package com.transtrack.core.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Role assignment entity mapped to V001 {@code user_roles} table.
 */
@Entity
@Table(name = "user_roles")
public class UserRole {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 30)
    private Role role;

    @Column(name = "company_id")
    private UUID companyId;

    @Column(name = "granted_at", nullable = false)
    private Instant grantedAt;

    protected UserRole() {
    }

    public UserRole(UUID id, UUID userId, Role role, UUID companyId, Instant grantedAt) {
        this.id = id;
        this.userId = userId;
        this.role = role;
        this.companyId = companyId;
        this.grantedAt = grantedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public Role getRole() {
        return role;
    }

    public UUID getCompanyId() {
        return companyId;
    }

    public Instant getGrantedAt() {
        return grantedAt;
    }
}
