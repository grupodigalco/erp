package com.digalco.erp.shared.infrastructure.erp.mapping;

import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;

public final class CountryProjectionResolver {

    private CountryProjectionResolver() {
    }

    public static Country toCountry(PostalCodeProjection projection) {
        CountryCode code = CountryCode.create(projection.countryCode());
        String name = MappingUtils.nullIfBlank(projection.country());
        if (name == null) {
            // ADR-007 bypass: the country name is optional — the projection may carry the alpha-2 code alone.
            return new Country(code, null);
        }
        return Country.create(code, name);
    }
}
