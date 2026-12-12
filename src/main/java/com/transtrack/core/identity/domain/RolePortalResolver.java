package com.transtrack.core.identity.domain;

import java.util.List;

/**
 * Resolves the dedicated navigation HTML page for each user role defined by Super Admin (and platform roles).
 */
public final class RolePortalResolver {

    private RolePortalResolver() {
    }

    public static String resolveRedirectUrl(List<Role> roles) {
        if (roles == null || roles.isEmpty()) {
            return "/";
        }
        if (roles.contains(Role.ADMIN_SUPER) || roles.contains(Role.ADMIN_OPS)) {
            return "/admin/dashboard.html";
        }
        if (roles.contains(Role.ADMIN_FINANCE)) {
            return "/admin/finance.html";
        }
        if (roles.contains(Role.ADMIN_SUPPORT)) {
            return "/admin/support.html";
        }
        if (roles.stream().anyMatch(Role::isBusiness)) {
            return "/business/dashboard.html";
        }
        if (roles.contains(Role.PARTNER_API)) {
            return "/partner/dashboard.html";
        }
        if (roles.contains(Role.OWNER)) {
            return "/owner/dashboard.html";
        }
        if (roles.contains(Role.DRIVER)) {
            return "/driver/dashboard.html";
        }
        if (roles.contains(Role.CUSTOMER)) {
            return "/customer/dashboard.html";
        }
        return "/";
    }
}
