package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.application.ports.PostalCodeRepository;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.PostalCodeEntry;
import com.digalco.erp.shared.domain.valueobjects.PostalCode;
import com.digalco.erp.shared.result.Result;

import java.util.Optional;

/**
 * Spring-free cascade orchestrator for the {@code postal-code-lookup}
 * capability. Drives the three {@link PostalCodeRepository} port steps in
 * order; halts on the first hit or the first {@link PostalCodeError.Technical}.
 * <p>
 * Decision tree (per design &sect;5.2 + spec scenarios 1&ndash;6):
 * <ol>
 *   <li>Defensive guard: a {@code null} {@code postalCode} short-circuits to
 *       {@link PostalCodeError.Validation} without touching the port.</li>
 *   <li>Step 1 &mdash; exact match via {@code findByFullCode}. Hit &rarr;
 *       resolve. {@code Technical} &rarr; propagate. Empty &rarr; continue.</li>
 *   <li>Step 2 &mdash; prefix-with-E via {@code findByPrefix}. The
 *       {@code E}-letter fallback lives INSIDE the adapter; the use case
 *       just sends the first two chars.</li>
 *   <li>Step 3 &mdash; country-only via {@code findByCountry}.</li>
 *   <li>All three empty &rarr; {@link PostalCodeError.NotFound}.</li>
 * </ol>
 *
 * <p><strong>Spring-free</strong>: no {@code @Service}, no {@code @Autowired},
 * no framework imports. Constructor-injected {@link PostalCodeRepository};
 * wired by {@code SharedConfiguration} in this same module.
 */
public final class LocatePostalCodeUseCaseImpl implements LocatePostalCodeUseCase {

    private static final int PREFIX_LENGTH = 2;

    private final PostalCodeRepository repo;

    public LocatePostalCodeUseCaseImpl(PostalCodeRepository repo) {
        this.repo = repo;
    }

    @Override
    public Result<PostalCodeEntry, PostalCodeError> execute(Country country, PostalCode postalCode) {
        // Defensive guard: VOs guarantee non-null at construction, but a caller
        // that bypasses the VO barrier reaches this point with null. The guard
        // avoids touching the port and emits a structured Validation.
        if (postalCode == null) {
            return new Result.Error<>(new PostalCodeError.Validation("postalCode es obligatorio"));
        }

        // STEP 1: exact match
        Result<Optional<PostalCodeEntry>, PostalCodeError> step1 = repo.findByFullCode(country, postalCode);
        if (step1 instanceof Result.Error<Optional<PostalCodeEntry>, PostalCodeError> e1) {
            // Framework failure &rarr; propagate without cascading past it.
            return new Result.Error<>(e1.cause());
        }
        Optional<PostalCodeEntry> hit1 = ((Result.Ok<Optional<PostalCodeEntry>, PostalCodeError>) step1).value();
        if (hit1.isPresent()) {
            return new Result.Ok<>(hit1.get());
        }

        // STEP 2: prefix with E-letter variant (the adapter does the SQL magic).
        // The first two chars of the postal code, after the VO's trim normalisation.
        String prefix = postalCode.value().substring(0, PREFIX_LENGTH);
        Result<Optional<PostalCodeEntry>, PostalCodeError> step2 = repo.findByPrefix(country, prefix);
        if (step2 instanceof Result.Error<Optional<PostalCodeEntry>, PostalCodeError> e2) {
            return new Result.Error<>(e2.cause());
        }
        Optional<PostalCodeEntry> hit2 = ((Result.Ok<Optional<PostalCodeEntry>, PostalCodeError>) step2).value();
        if (hit2.isPresent()) {
            return new Result.Ok<>(hit2.get());
        }

        // STEP 3: country only &mdash; last-resort fallback.
        Result<Optional<PostalCodeEntry>, PostalCodeError> step3 = repo.findByCountry(country);
        if (step3 instanceof Result.Error<Optional<PostalCodeEntry>, PostalCodeError> e3) {
            return new Result.Error<>(e3.cause());
        }
        Optional<PostalCodeEntry> hit3 = ((Result.Ok<Optional<PostalCodeEntry>, PostalCodeError>) step3).value();
        if (hit3.isPresent()) {
            return new Result.Ok<>(hit3.get());
        }

        // All three steps missed &rarr; NotFound. Legitimate business outcome, not a
        // technical failure. Lets a future consumer decide whether to (a) reject
        // the address, (b) fall back to a different provider, (c) prompt operator.
        return new Result.Error<>(new PostalCodeError.NotFound());
    }
}
