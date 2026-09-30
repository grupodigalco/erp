package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.application.ports.ErpPaymentMethodGateway;
import com.digalco.erp.shared.infrastructure.external.projection.PaymentMethodProjection;
import com.digalco.erp.shared.result.Result;

import java.util.Optional;

/**
 * Spring-free single-step orchestrator for the {@code payment-method-lookup}
 * capability. Single port invocation, no cascade (the {@code forpag} table
 * has no dirty-data variant on {@code DES}; the precedent's 3-step
 * {@code LocatePostalCodeUseCaseImpl} cascade is reduced to 1 step per
 * ADR-005 &sect;6 + proposal &sect;3.1 decision 1).
 * <p>
 * Decision tree (REQ-PML-1, REQ-PML-2, REQ-PML-10):
 * <ol>
 *   <li><strong>Defensive guard (REQ-PML-10)</strong>: {@code name == null}
 *       OR {@code name.isBlank()} short-circuits to
 *       {@link PaymentMethodError.Validation} WITHOUT touching the port
 *       (verified via {@code Mockito.verify(gateway, never()).findByName(any())}).
 *       The use case does NOT own business rules for "what constitutes a
 *       valid payment-method name" &mdash; Datom is the gatekeeper
 *       (ADR-001 &sect;2.2); the guard is purely defensive against callers
 *       that bypass the input validation layer.</li>
 *   <li><strong>Delegate</strong> to the port: {@code gateway.findByName(name)}
 *       (REQ-PML-5 row 1 &mdash; port signature uses ONLY domain /
 *       standard-library types).</li>
 *   <li><strong>Lift {@code Optional} &rarr; {@code Result}</strong>
 *       (REQ-PML-5 row 2): {@code Optional.of(p)} &rarr;
 *       {@code Result.Ok(p)}; {@code Optional.empty()} &rarr;
 *       {@code Result.Error(NotFound(name))} carrying the requested name
 *       verbatim for the HTTP-layer diagnostic message.</li>
 * </ol>
 *
 * <p><strong>Framework failures</strong> from the adapter (JDBC / JPA /
 * HTTP) propagate as unchecked exceptions &mdash; this use case is
 * Spring-free and does NOT translate them (REQ-PML-5 + design &sect;11.2).
 * The HTTP layer's {@code @RestControllerAdvice} chain owns the
 * framework-failure translation.
 *
 * <p><strong>Spring-free</strong>: no {@code @Service}, no
 * {@code @Autowired}, no framework imports. Constructor-injected
 * {@link ErpPaymentMethodGateway}; wired by {@code SharedConfiguration}.
 *
 * @see LocatePaymentMethodUseCase
 * @see ErpPaymentMethodGateway
 * @see PaymentMethodError
 */
public final class LocatePaymentMethodUseCaseImpl implements LocatePaymentMethodUseCase {

    private final ErpPaymentMethodGateway gateway;

    public LocatePaymentMethodUseCaseImpl(ErpPaymentMethodGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public Result<PaymentMethodProjection, PaymentMethodError> locate(String name) {
        // (1) Defensive guard &mdash; REQ-PML-10
        if (name == null || name.isBlank()) {
            return new Result.Error<>(
                    new PaymentMethodError.Validation("paymentMethod name is required"));
        }

        // (2) Delegate to the port (single step; no cascade).
        Optional<PaymentMethodProjection> hit = gateway.findByName(name);

        // (3) Lift Optional &rarr; Result. Framework exceptions from step (2)
        // propagate unchecked &mdash; the use case does not catch them.
        return hit.<Result<PaymentMethodProjection, PaymentMethodError>>map(Result.Ok::new)
                  .orElseGet(() -> new Result.Error<>(
                          new PaymentMethodError.NotFound(name)));
    }
}