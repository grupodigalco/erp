package com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.strategy;

import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.application.strategy.AbstractPostalCodeLookupStrategy;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;

public class OtherCountryPostalCodeLookupStrategy extends AbstractPostalCodeLookupStrategy {

    public OtherCountryPostalCodeLookupStrategy(ErpPostalCodeGateway gateway) {
        super(gateway);
    }

    @Override
    protected Result<PostalCodeProjection, PostalCodeError> fallback(Country country, String postalCode) {
        return fallbackToCountry(country);
    }

    @Override
    public boolean supports(Country country) {
        // Explicit rather than a true catch-all, so the factory dispatch does not depend on bean order.
        return !"ES".equals(country.code().value())
                && !"PT".equals(country.code().value());
    }
}
