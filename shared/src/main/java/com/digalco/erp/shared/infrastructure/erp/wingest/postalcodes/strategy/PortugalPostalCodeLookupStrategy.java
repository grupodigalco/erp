package com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.strategy;

import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.application.strategy.AbstractPostalCodeLookupStrategy;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.result.Result;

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
