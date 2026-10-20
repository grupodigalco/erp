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
        // Resto: mismo comportamiento que Portugal hoy. La contención falla → primer CP
        // del país (necesitamos 'pais' para el IVA). El país sin CPs → NotFound.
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
        // Todo país que no sea ES ni PT. Explícito (no "true"catch-all) para que
        // el dispatch sea determinista sin depender del orden de los beans.
        return !"ES".equals(country.code().value())
                && !"PT".equals(country.code().value());
    }
}
