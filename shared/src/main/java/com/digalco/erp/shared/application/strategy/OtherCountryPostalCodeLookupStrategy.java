package com.digalco.erp.shared.application.strategy;

import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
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
        // Todo país que no sea ES ni PT. Explícito (no "true" catch-all) para que
        // el dispatch sea determinista sin depender del orden de los beans.
        return !"ES".equals(country.code().value())
                && !"PT".equals(country.code().value());
    }
}
