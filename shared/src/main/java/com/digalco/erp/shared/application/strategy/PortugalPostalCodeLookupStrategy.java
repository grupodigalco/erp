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
        // Portugal: si la contención falla → fallback al primer CP del país (necesitamos
        // 'pais' poblado para el IVA). Si el país tampoco tiene CPs → NotFound.
        if (postalCode == null || postalCode.isBlank()) {
            return new Result.Error<>(new PostalCodeError.Validation("postalCode es obligatorio"));
        }
        return gateway.findByCodeContaining(country, postalCode)
                .<Result<PostalCodeProjection, PostalCodeError>>map(p -> new Result.Ok<>(p))
                .orElseGet(() -> gateway.findByCountry(country)
                        .<Result<PostalCodeProjection, PostalCodeError>>map(p -> new Result.Ok<>(p))
                        .orElseGet(() -> new Result.Error<>(new PostalCodeError.NotFound())));
    }

    @Override
    public boolean supports(Country country) {
        return "PT".equals(country.code().value());
    }
}
