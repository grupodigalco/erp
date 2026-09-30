package com.digalco.erp.shared.application.ports;

import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.infrastructure.external.projection.PostalCodeProjection;

import java.util.Optional;

/**
 * ERP-agnostic port for the {@code postal-code-lookup} capability. Returns
 * the reference-data projection directly &mdash; a database-row shape, not a
 * domain value object &mdash; because the lookup is a read-only fetch of
 * external reference data, not a domain operation (per AGENTS.md §2.1
 * exception clause and ADR-005 reference-data projections).
 * <p>
 * Three independent methods (not a single SQL-fragment method) preserve the
 * future SQLpyme adapter's ability to implement the same contract with a
 * single REST call + post-filter in Java. Per ADR-005 §2(a) and design §5.1:
 * <ol>
 *   <li>{@link #findByFullCode} &mdash; exact match on
 *       {@code (country, postalCode)}. Step 1 of the cascade.</li>
 *   <li>{@link #findByPrefix} &mdash; prefix match on the first two characters
 *       of the postal code, with the {@code E}-letter variant resolved
 *       INSIDE the adapter. Step 2.</li>
 *   <li>{@link #findByCountry} &mdash; first row for the country, ordered
 *       ascending by postal code (deterministic). Step 3.</li>
 * </ol>
 *
 * <p>Hard contract: the port signature uses domain types for the country
 * ({@link Country}) and a raw {@code String} for the postal-code argument
 * (the use case defensively rejects {@code null} via {@code PostalCodeError.Validation}).
 * The port returns {@link Optional} directly &mdash; empty means
 * "no row matched this step", NOT an error. Framework exceptions from the
 * adapter (e.g. JDBC failure) propagate to the caller; the use case is
 * Spring-free and does not see them.
 *
 * @see com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase
 */
public interface ErpPostalCodeGateway {

    Optional<PostalCodeProjection> findByFullCode(Country country, String postalCode);

    Optional<PostalCodeProjection> findByPrefix(Country country, String prefixTwoDigits);

    Optional<PostalCodeProjection> findByCountry(Country country);
}
