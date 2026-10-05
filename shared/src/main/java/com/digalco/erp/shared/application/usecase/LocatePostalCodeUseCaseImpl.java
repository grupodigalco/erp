package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;

import java.util.Optional;

public final class LocatePostalCodeUseCaseImpl implements LocatePostalCodeUseCase {

    private static final int PREFIX_LENGTH = 2;

    private final ErpPostalCodeGateway gateway;

    public LocatePostalCodeUseCaseImpl(ErpPostalCodeGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public Result<PostalCodeProjection, PostalCodeError> locate(Country country, String postalCode) {
        if (postalCode == null) {
            return new Result.Error<>(new PostalCodeError.Validation("postalCode es obligatorio"));
        }

        Optional<PostalCodeProjection> hit1 = gateway.findByFullCode(country, postalCode);
        if (hit1.isPresent()) {
            return new Result.Ok<>(hit1.get());
        }

        // The E-letter fallback lives in the @Query of the adapter, not in this use case.
        String prefix = postalCode.substring(0, Math.min(PREFIX_LENGTH, postalCode.length()));
        Optional<PostalCodeProjection> hit2 = gateway.findByPrefix(country, prefix);
        if (hit2.isPresent()) {
            return new Result.Ok<>(hit2.get());
        }

        Optional<PostalCodeProjection> hit3 = gateway.findByCountry(country);
        if (hit3.isPresent()) {
            return new Result.Ok<>(hit3.get());
        }

        // NotFound is a legitimate business outcome, not a technical failure.
        return new Result.Error<>(new PostalCodeError.NotFound());
    }
}
