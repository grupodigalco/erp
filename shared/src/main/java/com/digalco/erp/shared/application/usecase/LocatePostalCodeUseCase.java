package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.PostalCodeEntry;
import com.digalco.erp.shared.domain.valueobjects.PostalCode;
import com.digalco.erp.shared.result.Result;

/**
 * Cross-module entry point for the {@code postal-code-lookup} capability.
 * Given a country and a postal code, returns the matching
 * {@link PostalCodeEntry} (city, province, country) or a domain error.
 * <p>
 * Concrete orchestrator: {@link LocatePostalCodeUseCaseImpl}, wired by
 * {@code SharedConfiguration} via constructor injection of the
 * {@code PostalCodeRepository} port. The use case is consumed by the
 * customer / provider / sales / purchasing business modules when they
 * synchronize entities that carry address fields (RF-4, RF-5, RF-7, RF-8).
 *
 * @see PostalCodeRepository
 * @see PostalCodeError
 */
public interface LocatePostalCodeUseCase {

    Result<PostalCodeEntry, PostalCodeError> execute(Country country, PostalCode postalCode);
}
