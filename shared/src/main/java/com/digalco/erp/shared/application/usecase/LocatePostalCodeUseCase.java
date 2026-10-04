package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.infrastructure.external.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;

public interface LocatePostalCodeUseCase {

    Result<PostalCodeProjection, PostalCodeError> locate(Country country, String postalCode);
}
