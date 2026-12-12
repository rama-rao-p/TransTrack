package com.transtrack.core.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Core user entity mapped to V001 {@code users} table.
 */
@Entity
@Table(name = "users")
public class User {

    @Id
    private UUID id;

    @Column(name = "phone", nullable = false, unique = true, length = 20)
    private String phone;

    @Column(name = "username", unique = true, length = 80)
    private String username;

    @Column(name = "email", length = 255)
    private String email;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "pin_code", length = 12)
    private String pinCode;

    @Column(name = "address_line1", length = 200)
    private String addressLine1;

    @Column(name = "address_line2", length = 200)
    private String addressLine2;

    @Column(name = "city", length = 100)
    private String city;

    @Column(name = "state", length = 100)
    private String state;

    @Column(name = "country", length = 100)
    private String country;

    @Column(name = "latitude")
    private Double latitude;

    @Column(name = "longitude")
    private Double longitude;

    @Column(name = "password_hash", length = 100)
    private String passwordHash;

    @Column(name = "totp_secret", length = 64)
    private String totpSecret;

    @Column(name = "mfa_enabled", nullable = false)
    private boolean mfaEnabled = false;

    @Column(name = "must_change_password", nullable = false)
    private boolean mustChangePassword = false;

    @Column(name = "password_changed_at")
    private Instant passwordChangedAt;

    @Column(name = "partner_api_key", length = 80)
    private String partnerApiKey;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected User() {
    }

    public User(UUID id, String phone, String email, String fullName, boolean isActive, Instant createdAt) {
        this(id, phone, email, fullName, isActive, null, null, null, null, null, null, null, null, createdAt);
    }

    public User(
            UUID id,
            String phone,
            String email,
            String fullName,
            boolean isActive,
            String pinCode,
            String addressLine1,
            String addressLine2,
            String city,
            String state,
            String country,
            Double latitude,
            Double longitude,
            Instant createdAt
    ) {
        this.id = id;
        this.phone = phone;
        this.email = email;
        this.fullName = fullName;
        this.isActive = isActive;
        this.pinCode = pinCode;
        this.addressLine1 = addressLine1;
        this.addressLine2 = addressLine2;
        this.city = city;
        this.state = state;
        this.country = country;
        this.latitude = latitude;
        this.longitude = longitude;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public String getPhone() {
        return phone;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getEmail() {
        return email;
    }

    public String getFullName() {
        return fullName;
    }

    public boolean isActive() {
        return isActive;
    }

    public String getPinCode() {
        return pinCode;
    }

    public String getAddressLine1() {
        return addressLine1;
    }

    public String getAddressLine2() {
        return addressLine2;
    }

    public String getCity() {
        return city;
    }

    public String getState() {
        return state;
    }

    public String getCountry() {
        return country;
    }

    public Double getLatitude() {
        return latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getTotpSecret() {
        return totpSecret;
    }

    public boolean isMfaEnabled() {
        return mfaEnabled;
    }

    public void setActive(boolean active) {
        this.isActive = active;
    }

    public void configureAdminCredentials(String passwordHash, String totpSecret, boolean mfaEnabled) {
        this.passwordHash = passwordHash;
        this.totpSecret = totpSecret;
        this.mfaEnabled = mfaEnabled;
    }

    public void configureEnrolledCredentials(
            String username,
            String passwordHash,
            boolean mustChangePassword,
            String totpSecret,
            boolean mfaEnabled,
            String partnerApiKey
    ) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.mustChangePassword = mustChangePassword;
        this.totpSecret = totpSecret;
        this.mfaEnabled = mfaEnabled;
        this.partnerApiKey = partnerApiKey;
    }

    public void changePassword(String newPasswordHash, Instant changedAt) {
        this.passwordHash = newPasswordHash;
        this.mustChangePassword = false;
        this.passwordChangedAt = changedAt;
    }

    public boolean isMustChangePassword() {
        return mustChangePassword;
    }

    public Instant getPasswordChangedAt() {
        return passwordChangedAt;
    }

    public String getPartnerApiKey() {
        return partnerApiKey;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
