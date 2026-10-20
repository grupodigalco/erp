package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.application.strategy.PostalCodeLookupStrategyFactory;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;

public final class LocatePostalCodeUseCaseImpl implements LocatePostalCodeUseCase {

    private final PostalCodeLookupStrategyFactory factory;

    public LocatePostalCodeUseCaseImpl(PostalCodeLookupStrategyFactory factory) {
        this.factory = factory;
    }

    @Override
    public Result<PostalCodeProjection, PostalCodeError> locate(Country country, String postalCode) {
        return factory.forCountry(country).execute(country, postalCode);
    }
}
