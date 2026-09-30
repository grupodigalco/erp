package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.infrastructure.external.projection.PaymentMethodProjection;
import com.digalco.erp.shared.result.Result;

/**
 * Cross-module entry point for the {@code payment-method-lookup}
 * capability. Given a payment-method name, returns the matching
 * {@link PaymentMethodProjection} ({@code forpag}, {@code des},
 * {@code recimp}) or a structured error.
 * <p>
 * Concrete orchestrator: {@link LocatePaymentMethodUseCaseImpl},
 * wired by {@code SharedConfiguration} via constructor injection
 * of the {@code ErpPaymentMethodGateway} port. The use case will
 * be consumed by the customer / provider / sales / purchasing
 * business modules when they synchronize entities that carry a
 * {@code FORPAG char(2)} sink column (RF-4, RF-5, RF-7, RF-8).
 * <p>
 * The {@code name} argument is a raw {@code String} (no VO wrapper)
 * &mdash; the use case does not own business rules for "what
 * constitutes a valid payment-method name"; Datom is the gatekeeper
 * (ADR-001 &sect;2.2), and the bridge just passes the operator-typed
 * value through (REQ-PML-10, mirroring T-C9 of postal codes). The
 * use case performs a defensive null/blank guard and returns
 * {@link PaymentMethodError.Validation} when the caller bypasses
 * the input validation layer.
 *
 * @see ErpPaymentMethodGateway
 * @see PaymentMethodError
 */
public interface LocatePaymentMethodUseCase {

    /**
     * Locate a payment method by its name.
     * <p>
     * Decision tree:
     * <ol>
     *   <li>{@code name == null || name.isBlank()} &rarr;
     *       {@code Result.error(Validation)}; port NEVER invoked.</li>
     *   <li>{@code port.findByName(name)} returns {@code Optional.of(p)}
     *       &rarr; {@code Result.ok(p)}.</li>
     *   <li>{@code port.findByName(name)} returns {@code Optional.empty()}
     *       &rarr; {@code Result.error(NotFound(name))}.</li>
     * </ol>
     *
     * @param name the payment-method name (raw {@code String}; non-blank
     *             at the use-case boundary)
     * @return {@code Result.ok(projection)} on a hit,
     *         {@code Result.error(PaymentMethodError.Validation)} on
     *         null/blank input,
     *         {@code Result.error(PaymentMethodError.NotFound(name))}
     *         when the row does not exist
     */
    Result<PaymentMethodProjection, PaymentMethodError> locate(String name);
}