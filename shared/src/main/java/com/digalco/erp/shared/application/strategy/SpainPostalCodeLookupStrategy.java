package com.digalco.erp.shared.application.strategy;

import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;

public class SpainPostalCodeLookupStrategy extends AbstractPostalCodeLookupStrategy {

    public SpainPostalCodeLookupStrategy(ErpPostalCodeGateway gateway) {
        super(gateway);
    }

    @Override
    protected Result<PostalCodeProjection, PostalCodeError> fallback(Country country, String postalCode) {
        // Spain strict: pago un módulo de Códigos Postales al ERP Externo, los datos deberían
        // estar todos. Si contención falla → Error(NotFound) → HTTP 422. NO fallback a país
        // (sería asignar un CP arbitrario para IVA, operacionalmente incorrecto).
        return new Result.Error<>(new PostalCodeError.NotFound());
    }

    @Override
    public boolean supports(Country country) {
        return "ES".equals(country.code().value());
    }
}
