package com.digalco.erp.shared.application.strategy;

import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;

public abstract class AbstractPostalCodeLookupStrategy implements PostalCodeLookupStrategy {

    private final ErpPostalCodeGateway gateway;

    protected AbstractPostalCodeLookupStrategy(ErpPostalCodeGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public final Result<PostalCodeProjection, PostalCodeError> execute(Country country, String postalCode) {
        if (postalCode == null || postalCode.isBlank()) {
            return new Result.Error<>(new PostalCodeError.Validation("postalCode es obligatorio"));
        }
        return gateway.findByCodeContaining(country, postalCode)
                .<Result<PostalCodeProjection, PostalCodeError>>map(p -> new Result.Ok<>(p))
                .orElseGet(() -> fallback(country, postalCode));
    }

    protected Result<PostalCodeProjection, PostalCodeError> fallbackToCountry(Country country) {
        return gateway.findByCountry(country)
                .<Result<PostalCodeProjection, PostalCodeError>>map(p -> new Result.Ok<>(p))
                .orElseGet(() -> new Result.Error<>(new PostalCodeError.NotFound()));
    }

    protected abstract Result<PostalCodeProjection, PostalCodeError> fallback(Country country, String postalCode);
}
