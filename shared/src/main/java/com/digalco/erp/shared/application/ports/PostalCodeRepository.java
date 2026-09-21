package com.digalco.erp.shared.application.ports;

import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.PostalCodeEntry;
import com.digalco.erp.shared.domain.valueobjects.PostalCode;
import com.digalco.erp.shared.result.Result;

import java.util.Optional;

/**
 * ERP-agnostic port for the {@code postal-code-lookup} capability.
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
 * <p>Hard contract: the port signature uses domain types only &mdash; no
 * {@code String} raw type outside the VOs, no JPA / JDBC / HTTP types.
 * The use case maps the port's {@code Optional<PostalCodeEntry>} onto its own
 * {@code Result<PostalCodeEntry, PostalCodeError>} contract.
 *
 * <p>Returns:
 * <ul>
 *   <li>{@link Result.Ok} with {@code Optional.of(p)} on hit.</li>
 *   <li>{@link Result.Ok} with {@code Optional.empty()} on miss &mdash; the use case
 *       owns the {@link PostalCodeError.NotFound} decision.</li>
 *   <li>{@link Result.Error} with {@link PostalCodeError.Technical} on
 *       framework failure &mdash; the use case halts the cascade.</li>
 * </ul>
 */
public interface PostalCodeRepository {

    Result<Optional<PostalCodeEntry>, PostalCodeError> findByFullCode(Country country, PostalCode postalCode);

    Result<Optional<PostalCodeEntry>, PostalCodeError> findByPrefix(Country country, String prefixTwoDigits);

    Result<Optional<PostalCodeEntry>, PostalCodeError> findByCountry(Country country);
}
