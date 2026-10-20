package com.digalco.erp.shared.application.strategy;

import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;

public class PortugalPostalCodeLookupStrategy implements PostalCodeLookupStrategy {

    private final ErpPostalCodeGateway gateway;

    public PortugalPostalCodeLookupStrategy(ErpPostalCodeGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public Result<PostalCodeProjection, PostalCodeError> execute(Country country, String postalCode) {
        // TODO C4: Portugal lookup — findByCodeContaining hit → Ok; miss → fallback al primer CP del país.
        throw new UnsupportedOperationException(
                "PortugalPostalCodeLookupStrategy.execute not yet implemented — see C4");
    }

    @Override
    public boolean supports(Country country) {
        return "PT".equals(country.code().value());
    }
}
