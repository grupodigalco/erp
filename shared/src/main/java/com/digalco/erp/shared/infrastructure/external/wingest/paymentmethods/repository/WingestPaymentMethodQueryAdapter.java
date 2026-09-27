package com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.repository;

import com.digalco.erp.shared.application.ports.ExternalPaymentMethodQuery;
import com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.entity.PaymentMethodsEntity;
import com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.mapper.PaymentMethodsEntityMapper;
import com.digalco.erp.shared.infrastructure.projection.PaymentMethodProjection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Wingest implementation of the
 * {@link com.digalco.erp.shared.application.ports.ExternalPaymentMethodQuery}
 * port. Single delegation: invokes
 * {@link PaymentMethodsJpaRepository#findFirstByDesIgnoreCase(String)} (the
 * one derived query), maps the result via
 * {@link PaymentMethodsEntityMapper#toProjection(PaymentMethodsEntity)}, and
 * returns the projection. No cascade, no {@code @Query}, no JPQL strings,
 * no SQL composition &mdash; the {@code adapterNeverComposesSql} reflection
 * test pins this invariant from REQ-PML-9 + design &sect;7.3.
 *
 * <h2>SQLpyme-readiness contract</h2>
 *
 * The adapter body is a single line of delegation:
 * <pre>
 * return repository.findFirstByDesIgnoreCase(name).map(PaymentMethodsEntityMapper::toProjection);
 * </pre>
 * All Wingest-specific ugliness (the {@code char(2)} PK, the
 * {@code varchar(100)} collation, the {@code bit} flag, the
 * {@code findFirstByDesIgnoreCase} derived query) lives in this adapter
 * + the Spring Data interface. A future SQLpyme adapter implements the
 * SAME single-method port with one REST call + a Java
 * {@code .filter(p -&gt; p.des().equalsIgnoreCase(name)).findFirst()}, and
 * the projection, the use case, and the rest of the bridge do NOT change
 * (REQ-PML-5 + ADR-005 &sect;"Reference-data projections").
 *
 * <h2>Trim happens at TWO layers (per design &sect;8.2)</h2>
 *
 * <ol>
 *   <li>The JPA layer: Hibernate's default {@code StringType} trims
 *       trailing spaces from {@code char(N)} columns on read at the JDBC
 *       boundary (verified by C1's {@code PaymentMethodsEntityMappingIT}
 *       scenario {@code mapsForpagPkThroughTrimmedStringConverter}).
 *       The {@code FORPAG} field cannot carry
 *       {@code @Convert(TrimmedStringConverter.class)} because JPA
 *       forbids {@code @Convert} on {@code @Id}-annotated fields
 *       (Hibernate 7.4 enforces it).</li>
 *   <li>This adapter (via the mapper): the static
 *       {@link PaymentMethodsEntityMapper#toProjection(PaymentMethodsEntity)}
 *       applies {@code safeTrim(forpag)} defensively as the last step on
 *       the projection, protecting both the direct unit-test
 *       instantiation path (no JPA in play) and any read that bypasses
 *       Hibernate's default trim.</li>
 * </ol>
 *
 * <h2>Framework exception propagation (REQ-PML-5 + design &sect;11.2)</h2>
 *
 * Framework exceptions from JDBC / JPA ({@code DataAccessException},
 * Hibernate exceptions, etc.) propagate as unchecked exceptions to the
 * caller. This adapter does NOT translate them to {@code Result.error}
 * (mirrors the postal-codes precedent after T-C9). The HTTP layer's
 * {@code @RestControllerAdvice} chain owns the framework-failure
 * translation (503). The use case
 * ({@code LocatePaymentMethodUseCaseImpl}) is Spring-free and sees the
 * exception only as the cause-of-failure from the port.
 *
 * <h2>Precedence contract</h2>
 *
 * This {@code @Component} ships without {@code @ConditionalOnProperty}
 * in this change. The deferred {@code wingest-payment-methods-adapter}
 * change adds the {@code @ConditionalOnProperty} selection mechanism
 * (per ADR-005 &sect;2(c)) so a future SQLpyme adapter does not co-wire
 * as an ambiguous bean. Until then, this adapter wins because it is the
 * only {@code ExternalPaymentMethodQuery} on the classpath.
 *
 * <h2>Constructor injection (AGENTS.md &sect;3 + clean-architecture
 * skill diagnostic 5)</h2>
 *
 * Single constructor parameter, no {@code @Autowired}, no field
 * injection. The {@link PaymentMethodsJpaRepository} dependency is the
 * only collaborator.
 *
 * @see com.digalco.erp.shared.application.ports.ExternalPaymentMethodQuery
 * @see PaymentMethodsJpaRepository
 * @see PaymentMethodsEntityMapper
 */
@Component
public final class WingestPaymentMethodQueryAdapter implements ExternalPaymentMethodQuery {

    private static final Logger log = LoggerFactory.getLogger(WingestPaymentMethodQueryAdapter.class);

    private final PaymentMethodsJpaRepository repository;

    /**
     * Constructor-injected Spring Data repository. No {@code @Autowired}
     * (AGENTS.md &sect;3: constructor injection is mandatory; no field
     * injection). The repository is the single collaborator; the mapper
     * is a static utility invoked by method reference at the
     * delegation point.
     *
     * @param repository the Spring Data interface for the {@code forpag} table
     */
    public WingestPaymentMethodQueryAdapter(PaymentMethodsJpaRepository repository) {
        this.repository = repository;
    }

    /**
     * Look up the single payment-method row whose {@code DES} matches
     * the supplied {@code name} (case-insensitive equality on the
     * {@code DES} column, handled by the
     * {@code findFirstByDesIgnoreCase} derived query). Returns
     * {@code Optional.of(projection)} on a hit, {@code Optional.empty()}
     * on a miss; framework exceptions propagate unchecked.
     *
     * @param name the payment-method name to look up (non-blank; the use
     *             case defensively rejects {@code null} / blank before
     *             calling this adapter)
     * @return the matching {@link PaymentMethodProjection} as
     *         {@link Optional}, or {@link Optional#empty()} when no row
     *         matches
     */
    @Override
    public Optional<PaymentMethodProjection> findByName(String name) {
        log.debug("Wingest JDBC lookup (des={})", name);
        Optional<PaymentMethodsEntity> hit = repository.findFirstByDesIgnoreCase(name);
        return hit.map(PaymentMethodsEntityMapper::toProjection);
    }
}