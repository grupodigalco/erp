package com.digalco.erp.shared.infrastructure.erp.mapping;

import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;

import java.util.Locale;

public final class CountryProjectionResolver {

    private CountryProjectionResolver() {
    }

    public static Country toCountry(PostalCodeProjection projection) {
        CountryCode code = new CountryCode(normalise(projection.countryCode()));
        String name = MappingUtils.nullIfBlank(projection.country());
        if (name == null) {
            // ADR-007 bypass: the country name is optional — the projection may carry the alpha-2 code alone.
            return new Country(code, null);
        }
        return Country.create(code, name);
    }

    // ADR-007 bypass: the value object no longer validates the alpha-2, so the mapper keeps the
    // normalisation of the persisted column (trim + uppercase) without rejecting the row.
    private static String normalise(String countryCode) {
        return countryCode == null ? null : countryCode.trim().toUpperCase(Locale.ROOT);
    }
}
