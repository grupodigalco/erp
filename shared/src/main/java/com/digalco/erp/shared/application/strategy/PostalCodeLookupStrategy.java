package com.digalco.erp.shared.application.strategy;

import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;

public interface PostalCodeLookupStrategy {

    Result<PostalCodeProjection, PostalCodeError> execute(Country country, String postalCode);

    boolean supports(Country country);
}
