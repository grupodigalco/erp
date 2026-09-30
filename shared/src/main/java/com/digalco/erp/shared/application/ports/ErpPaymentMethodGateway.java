package com.digalco.erp.shared.application.ports;

import com.digalco.erp.shared.infrastructure.external.projection.PaymentMethodProjection;

import java.util.Optional;

/**
 * ERP-agnostic port for the {@code payment-method-lookup} capability.
 * Returns the reference-data projection directly &mdash; a database-row
 * shape, not a domain value object &mdash; because the lookup is a
 * read-only fetch of external reference data, not a domain operation
 * (per AGENTS.md &sect;2.1 exception clause and ADR-005
 * "Reference-data projections").
 * <p>
 * Exactly ONE method (not three like {@code ErpPostalCodeGateway})
 * because the {@code forpag.DES} column is clean: no {@code E}-letter
 * prefix history, no dirty-data variant, no cascade needed (ADR-005
 * &sect;6 + proposal &sect;3.1 decision 1). The single-step contract
 * preserves SQLpyme-readiness: a future REST adapter implements it as
 * one HTTP call + a Java post-filter, with no changes to the
 * projection, the port or the use case.
 * <p>
 * Hard contract (REQ-PML-5):
 * <ul>
 *   <li>Port signature uses ONLY domain / standard-library types
 *       &mdash; {@code String name} in, {@code Optional<PaymentMethodProjection>}
 *       out. No {@code Result} wrapper, no {@code throws} clause, no
 *       JPA / JDBC / HTTP types in the signature.</li>
 *   <li>NO {@code @Query}, NO {@code @Repository}, NO {@code @Component},
 *       NO Spring / JPA annotations on the port interface itself.</li>
 *   <li>NO write methods ({@code save}, {@code delete}, {@code upsert},
 *       {@code merge}, {@code persist}, {@code remove}); the
 *       reference-data projection pattern is read-only by construction
 *       (REQ-PML-6).</li>
 *   <li>Port returns {@link Optional} directly &mdash; empty means
 *       "no row matched", NOT an error. Framework exceptions from the
 *       adapter (e.g. JDBC failure) propagate unchecked to the caller;
 *       the use case is Spring-free and does not see them.</li>
 * </ul>
 *
 * @see com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase
 * @see PaymentMethodProjection
 */
public interface ErpPaymentMethodGateway {

    /**
     * Look up the single payment-method row whose {@code DES} matches
     * the supplied {@code name} (case-insensitive match on the column
     * is delegated to the adapter's Spring Data derived query
     * {@code findFirstByDesIgnoreCase}).
     *
     * @param name the payment-method name (non-blank; the use case
     *             defensively rejects {@code null} / blank via
     *             {@code PaymentMethodError.Validation})
     * @return {@code Optional.of(projection)} on a hit, {@code Optional.empty()}
     *         on a miss; never {@code null}
     */
    Optional<PaymentMethodProjection> findByName(String name);
}