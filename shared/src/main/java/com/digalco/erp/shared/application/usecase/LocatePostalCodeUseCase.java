package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.infrastructure.external.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;

/**
 * Cross-module entry point for the {@code postal-code-lookup} capability.
 * Given a country and a postal code, returns the matching
 * {@link PostalCodeProjection} (codpos, city, province, country, countryCode)
 * or a structured error.
 * <p>
 * Concrete orchestrator: {@link LocatePostalCodeUseCaseImpl}, wired by
 * {@code SharedConfiguration} via constructor injection of the
 * {@code ErpPostalCodeGateway} port. The use case is consumed by the
 * customer / provider / sales / purchasing business modules when they
 * synchronize entities that carry address fields (RF-4, RF-5, RF-7, RF-8).
 * <p>
 * The {@code postalCode} argument is a raw {@code String} (no VO wrapper)
 * because the projection is itself a row-shaped type from
 * {@code infrastructure/external/projection/}; using VOs at both ends of the use case
 * would mix domain validation rules with reference-data lookups (per
 * AGENTS.md §2.1 exception clause). The use case performs a defensive
 * null-guard and returns {@link PostalCodeError.Validation} when the caller
 * bypasses the input validation layer.
 *
 * @see ErpPostalCodeGateway
 * @see PostalCodeError
 */
public interface LocatePostalCodeUseCase {

    Result<PostalCodeProjection, PostalCodeError> locate(Country country, String postalCode);
}
