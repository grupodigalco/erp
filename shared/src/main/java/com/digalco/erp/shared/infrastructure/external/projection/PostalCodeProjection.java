package com.digalco.erp.shared.infrastructure.external.projection;

public record PostalCodeProjection(
        String codpos,
        String city,
        String province,
        String country,
        String countryCode) {
}
