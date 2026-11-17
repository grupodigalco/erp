package com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.strategy;

import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.application.strategy.AbstractPostalCodeLookupStrategy;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.result.Result;

/**
 * Kept as a class of its own, separate from {@code OtherCountryPostalCodeLookupStrategy},
 * as an explicit extension slot for the main market (Portugal), per ADR-016 §4.1 and
 * ADR-017 §8. Today it shares the per-country fallback behaviour of the other-country
 * strategy, but its dedicated class is where a Portugal-specific rule would land.
 */
public class PortugalPostalCodeLookupStrategy extends AbstractPostalCodeLookupStrategy {

    public PortugalPostalCodeLookupStrategy(ErpPostalCodeGateway gateway) {
        super(gateway);
    }

    @Override
    protected Result<PostalCodeProjection, PostalCodeError> fallback(Country country, String postalCode) {
        return fallbackToCountry(country);
    }

    @Override
    public boolean supports(Country country) {
        return CountryCode.PORTUGAL.equals(country.code());
    }
}
