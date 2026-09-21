package com.digalco.erp.shared.application.ports;

import com.digalco.erp.shared.application.usecase.ErrorPostalCode;
import com.digalco.erp.shared.domain.valueobjects.Pais;
import com.digalco.erp.shared.domain.valueobjects.Poblacion;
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
 *   <li>{@link #buscarPorCodigoCompleto} — exact match on
 *       {@code (pais, codigo)}. Step 1 of the cascade.</li>
 *   <li>{@link #buscarPorPrefijo} — prefix match on the first two characters
 *       of the postal code, with the {@code E}-letter variant resolved
 *       INSIDE the adapter. Step 2.</li>
 *   <li>{@link #buscarPorPais} — first row for the country, ordered
 *       ascending by postal code (deterministic). Step 3.</li>
 * </ol>
 *
 * <p>Hard contract: the port signature uses domain types only — no
 * {@code String} raw type outside the VOs, no JPA / JDBC / HTTP types.
 * The use case maps the port's {@code Optional<Poblacion>} onto its own
 * {@code Result<Poblacion, ErrorPostalCode>} contract.
 *
 * <p>Returns:
 * <ul>
 *   <li>{@link Result.Ok} with {@code Optional.of(p)} on hit.</li>
 *   <li>{@link Result.Ok} with {@code Optional.empty()} on miss — the use case
 *       owns the {@link ErrorPostalCode.NotFound} decision.</li>
 *   <li>{@link Result.Error} with {@link ErrorPostalCode.TechnicalError} on
 *       framework failure — the use case halts the cascade.</li>
 * </ul>
 */
public interface PoblacionRepository {

    Result<Optional<Poblacion>, ErrorPostalCode> buscarPorCodigoCompleto(Pais pais, PostalCode codigo);

    Result<Optional<Poblacion>, ErrorPostalCode> buscarPorPrefijo(Pais pais, String prefijoDosDigitos);

    Result<Optional<Poblacion>, ErrorPostalCode> buscarPorPais(Pais pais);
}
