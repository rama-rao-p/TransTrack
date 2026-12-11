package com.transtrack.core.identity.api.dto;

/**
 * Human-readable address resolved from GPS coordinates or PIN code.
 */
public record AddressLookupResponse(
        boolean resolved,
        String addressLine1,
        String addressLine2,
        String city,
        String state,
        String country,
        String pinCode
) {
    public static AddressLookupResponse unresolved() {
        return new AddressLookupResponse(false, "", "", "", "", "", "");
    }
}
