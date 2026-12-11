package com.transtrack.core.identity.domain;

/**
 * Platform roles assignable in {@code user_roles}.
 */
public enum Role {
    CUSTOMER,
    OWNER,
    DRIVER,
    BIZ_ADMIN,
    BIZ_BOOKER,
    BIZ_APPROVER,
    BIZ_FINANCE,
    BIZ_VIEWER,
    ADMIN_SUPER,
    ADMIN_OPS,
    ADMIN_FINANCE,
    ADMIN_SUPPORT,
    PARTNER_API;

    public boolean isAdmin() {
        return this == ADMIN_SUPER || this == ADMIN_OPS || this == ADMIN_FINANCE || this == ADMIN_SUPPORT;
    }

    public boolean isBusiness() {
        return this == BIZ_ADMIN || this == BIZ_BOOKER || this == BIZ_APPROVER
                || this == BIZ_FINANCE || this == BIZ_VIEWER;
    }
}
