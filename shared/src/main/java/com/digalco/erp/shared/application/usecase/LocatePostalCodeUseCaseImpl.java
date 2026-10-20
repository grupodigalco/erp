package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;

import java.util.Optional;

public final class LocatePostalCodeUseCaseImpl implements LocatePostalCodeUseCase {

    private final ErpPostalCodeGateway gateway;

    public LocatePostalCodeUseCaseImpl(ErpPostalCodeGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public Result<PostalCodeProjection, PostalCodeError> locate(Country country, String postalCode) {
        if (postalCode == null || postalCode.isBlank()) {
            return new Result.Error<>(new PostalCodeError.Validation("postalCode es obligatorio"));
        }

        Optional<PostalCodeProjection> hit = gateway.findByCodeContaining(country, postalCode);
        if (hit.isPresent()) {
            return new Result.Ok<>(hit.get());
        }

        // Interim behaviour (pre-Strategy-Pattern): country fallback for every country.
        // The ES -> Error / PT + Resto -> country differentiation arrives in C1-C6.
        Optional<PostalCodeProjection> countryHit = gateway.findByCountry(country);
        if (countryHit.isPresent()) {
            return new Result.Ok<>(countryHit.get());
        }

        // NotFound is a legitimate business outcome, not a technical failure.
        return new Result.Error<>(new PostalCodeError.NotFound());
    }
}
