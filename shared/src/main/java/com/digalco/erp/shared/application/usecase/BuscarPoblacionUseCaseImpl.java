package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.application.ports.PoblacionRepository;
import com.digalco.erp.shared.domain.valueobjects.Pais;
import com.digalco.erp.shared.domain.valueobjects.Poblacion;
import com.digalco.erp.shared.domain.valueobjects.PostalCode;
import com.digalco.erp.shared.result.Result;

import java.util.Optional;

/**
 * Spring-free cascade orchestrator for the {@code postal-code-lookup}
 * capability. Drives the three {@link PoblacionRepository} port steps in
 * order; halts on the first hit or the first {@link ErrorPostalCode.TechnicalError}.
 * <p>
 * Decision tree (per design §5.2 + spec scenarios 1–6):
 * <ol>
 *   <li>Defensive guard: a {@code null} {@code codigoPostal} short-circuits to
 *       {@link ErrorPostalCode.ValidationError} without touching the port.</li>
 *   <li>Step 1 — exact match via {@code buscarPorCodigoCompleto}. Hit →
 *       resolve. {@code TechnicalError} → propagate. Empty → continue.</li>
 *   <li>Step 2 — prefix-with-E via {@code buscarPorPrefijo}. The
 *       {@code E}-letter fallback lives INSIDE the adapter; the use case
 *       just sends the first two chars.</li>
 *   <li>Step 3 — country-only via {@code buscarPorPais}.</li>
 *   <li>All three empty → {@link ErrorPostalCode.NotFound}.</li>
 * </ol>
 *
 * <p><strong>Spring-free</strong>: no {@code @Service}, no {@code @Autowired},
 * no framework imports. Constructor-injected {@link PoblacionRepository};
 * wired by {@code SharedConfiguration} in this same module.
 */
public final class BuscarPoblacionUseCaseImpl implements BuscarPoblacionUseCase {

    private static final int PREFIX_LENGTH = 2;

    private final PoblacionRepository repo;

    public BuscarPoblacionUseCaseImpl(PoblacionRepository repo) {
        this.repo = repo;
    }

    @Override
    public Result<Poblacion, ErrorPostalCode> execute(Pais pais, PostalCode codigoPostal) {
        // Defensive guard: VOs guarantee non-null at construction, but a caller
        // that bypasses the VO barrier reaches this point with null. The guard
        // avoids touching the port and emits a structured ValidationError.
        if (codigoPostal == null) {
            return new Result.Error<>(new ErrorPostalCode.ValidationError("codigoPostal es obligatorio"));
        }

        // STEP 1: exact match
        Result<Optional<Poblacion>, ErrorPostalCode> step1 = repo.buscarPorCodigoCompleto(pais, codigoPostal);
        if (step1 instanceof Result.Error<Optional<Poblacion>, ErrorPostalCode> e1) {
            // Framework failure → propagate without cascading past it.
            return new Result.Error<>(e1.cause());
        }
        Optional<Poblacion> hit1 = ((Result.Ok<Optional<Poblacion>, ErrorPostalCode>) step1).value();
        if (hit1.isPresent()) {
            return new Result.Ok<>(hit1.get());
        }

        // STEP 2: prefix with E-letter variant (the adapter does the SQL magic).
        // The first two chars of the postal code, after the VO's trim normalisation.
        String prefijo = codigoPostal.value().substring(0, PREFIX_LENGTH);
        Result<Optional<Poblacion>, ErrorPostalCode> step2 = repo.buscarPorPrefijo(pais, prefijo);
        if (step2 instanceof Result.Error<Optional<Poblacion>, ErrorPostalCode> e2) {
            return new Result.Error<>(e2.cause());
        }
        Optional<Poblacion> hit2 = ((Result.Ok<Optional<Poblacion>, ErrorPostalCode>) step2).value();
        if (hit2.isPresent()) {
            return new Result.Ok<>(hit2.get());
        }

        // STEP 3: country only — last-resort fallback.
        Result<Optional<Poblacion>, ErrorPostalCode> step3 = repo.buscarPorPais(pais);
        if (step3 instanceof Result.Error<Optional<Poblacion>, ErrorPostalCode> e3) {
            return new Result.Error<>(e3.cause());
        }
        Optional<Poblacion> hit3 = ((Result.Ok<Optional<Poblacion>, ErrorPostalCode>) step3).value();
        if (hit3.isPresent()) {
            return new Result.Ok<>(hit3.get());
        }

        // All three steps missed → NotFound. Legitimate business outcome, not a
        // technical failure. Lets a future consumer decide whether to (a) reject
        // the address, (b) fall back to a different provider, (c) prompt operator.
        return new Result.Error<>(new ErrorPostalCode.NotFound());
    }
}
