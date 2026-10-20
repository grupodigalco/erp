package com.digalco.erp.shared.application.strategy;

import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;

public class OtherCountryPostalCodeLookupStrategy implements PostalCodeLookupStrategy {

    private final ErpPostalCodeGateway gateway;

    public OtherCountryPostalCodeLookupStrategy(ErpPostalCodeGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public Result<PostalCodeProjection, PostalCodeError> execute(Country country, String postalCode) {
        // TODO C6: Resto lookup — findByCodeContaining hit → Ok; miss → fallback al primer CP del país.
        throw new UnsupportedOperationException(
                "OtherCountryPostalCodeLookupStrategy.execute not yet implemented — see C6");
    }

    @Override
    public boolean supports(Country country) {
        // Todo país que no sea ES ni PT. Explícito (no "true"catch-all) para que
        // el dispatch sea determinista sin depender del orden de los beans.
        return !"ES".equals(country.code().value())
                && !"PT".equals(country.code().value());
    }
}
