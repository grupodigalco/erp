package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.infrastructure.external.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;

import java.util.Optional;

/**
 * Spring-free cascade orchestrator for the {@code postal-code-lookup}
 * capability. Drives the three {@link ErpPostalCodeGateway} port steps in
 * order; halts on the first hit.
 * <p>
 * Decision tree (per design &sect;5.2 + spec scenarios 1&ndash;6):
 * <ol>
 *   <li>Defensive guard: a {@code null} {@code postalCode} short-circuits to
 *       {@link PostalCodeError.Validation} without touching the port.</li>
 *   <li>Step 1 &mdash; exact match via {@code findByFullCode}. Hit &rarr;
 *       resolve. Empty &rarr; continue.</li>
 *   <li>Step 2 &mdash; prefix-with-E via {@code findByPrefix}. The
 *       {@code E}-letter fallback lives INSIDE the adapter; the use case
 *       just sends the first two chars of the postal code.</li>
 *   <li>Step 3 &mdash; country-only via {@code findByCountry}.</li>
 *   <li>All three empty &rarr; {@link PostalCodeError.NotFound}.</li>
 * </ol>
 *
 * <p>Framework failures from the adapter (JDBC / JPA / HTTP) propagate as
 * unchecked exceptions; this use case is Spring-free and does not translate
 * them. The HTTP layer translates them via the standard
 * {@code @ExceptionHandler} chain.
 *
 * <p><strong>Spring-free</strong>: no {@code @Service}, no {@code @Autowired},
 * no framework imports. Constructor-injected {@link ErpPostalCodeGateway};
 * wired by {@code SharedConfiguration} in this same module.
 */
public final class LocatePostalCodeUseCaseImpl implements LocatePostalCodeUseCase {

    private static final int PREFIX_LENGTH = 2;

    private final ErpPostalCodeGateway gateway;

    public LocatePostalCodeUseCaseImpl(ErpPostalCodeGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public Result<PostalCodeProjection, PostalCodeError> locate(Country country, String postalCode) {
        // Defensive guard: a caller that bypasses the input validation layer
        // reaches this point with null. The guard avoids touching the port
        // and emits a structured Validation.
        if (postalCode == null) {
            return new Result.Error<>(new PostalCodeError.Validation("postalCode es obligatorio"));
        }

        // STEP 1: exact match
        Optional<PostalCodeProjection> hit1 = gateway.findByFullCode(country, postalCode);
        if (hit1.isPresent()) {
            return new Result.Ok<>(hit1.get());
        }

        // STEP 2: prefix with E-letter variant (the adapter does the SQL magic).
        // The first two chars of the postal code; the E-letter fallback lives in the @Query.
        String prefix = postalCode.substring(0, Math.min(PREFIX_LENGTH, postalCode.length()));
        Optional<PostalCodeProjection> hit2 = gateway.findByPrefix(country, prefix);
        if (hit2.isPresent()) {
            return new Result.Ok<>(hit2.get());
        }

        // STEP 3: country only &mdash; last-resort fallback.
        Optional<PostalCodeProjection> hit3 = gateway.findByCountry(country);
        if (hit3.isPresent()) {
            return new Result.Ok<>(hit3.get());
        }

        // All three steps missed &rarr; NotFound. Legitimate business outcome, not a
        // technical failure. Lets a future consumer decide whether to (a) reject
        // the address, (b) fall back to a different provider, (c) prompt operator.
        return new Result.Error<>(new PostalCodeError.NotFound());
    }
}
