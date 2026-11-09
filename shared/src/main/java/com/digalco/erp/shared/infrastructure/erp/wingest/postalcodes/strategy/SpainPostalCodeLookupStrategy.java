package com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.strategy;

import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.application.strategy.AbstractPostalCodeLookupStrategy;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.result.Result;

public class SpainPostalCodeLookupStrategy extends AbstractPostalCodeLookupStrategy {

    public SpainPostalCodeLookupStrategy(ErpPostalCodeGateway gateway) {
        super(gateway);
    }

    @Override
    protected Result<PostalCodeProjection, PostalCodeError> fallback(Country country, String postalCode) {
        // Spain's external ERP has a paid postal-code module and its data should be
        // complete: a miss is an anomaly, not a reason to substitute an arbitrary row.
        return new Result.Error<>(new PostalCodeError.NotFound());
    }

    @Override
    public boolean supports(Country country) {
        return CountryCode.SPAIN.equals(country.code());
    }
}
