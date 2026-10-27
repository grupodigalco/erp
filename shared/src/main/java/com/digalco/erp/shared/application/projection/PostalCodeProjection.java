package com.digalco.erp.shared.application.projection;

public record PostalCodeProjection(
        String postalCode,
        String city,
        String province,
        String country,
        String countryCode) {
}
