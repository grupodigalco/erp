package com.digalco.erp.shared.application.strategy;

import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;

public class SpainPostalCodeLookupStrategy implements PostalCodeLookupStrategy {

    private final ErpPostalCodeGateway gateway;

    public SpainPostalCodeLookupStrategy(ErpPostalCodeGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public Result<PostalCodeProjection, PostalCodeError> execute(Country country, String postalCode) {
        // TODO C2: Spain lookup — findByCodeContaining hit → Ok; miss → Error(NotFound), NO country fallback.
        throw new UnsupportedOperationException(
                "SpainPostalCodeLookupStrategy.execute not yet implemented — see C2");
    }

    @Override
    public boolean supports(Country country) {
        return "ES".equals(country.code().value());
    }
}
