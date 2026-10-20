package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;

import java.util.Optional;

public final class PostalCodeProjectionResolver {

    private final LocatePostalCodeUseCase locatePostalCodeUseCase;

    public PostalCodeProjectionResolver(LocatePostalCodeUseCase locatePostalCodeUseCase) {
        this.locatePostalCodeUseCase = locatePostalCodeUseCase;
    }

    public Optional<PostalCodeProjection> resolve(String postalCode, CountryCode countryCode) {
        if (postalCode == null || postalCode.isBlank()) {
            return Optional.empty();
        }
        Result<PostalCodeProjection, PostalCodeError> result =
                locatePostalCodeUseCase.locate(new Country(countryCode, null), postalCode);
        return result instanceof Result.Ok<PostalCodeProjection, PostalCodeError> ok
                ? Optional.of(ok.value())
                : Optional.empty();
    }
}
