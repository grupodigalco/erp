package com.digalco.erp.customer.infrastructure.external.wingest.adapter;

import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.ports.ErpCustomerGateway;
import com.digalco.erp.customer.application.usecase.CustomerMapper;
import com.digalco.erp.customer.application.usecase.ErrorSincronizacion;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.CustomerEntityMapper;
import com.digalco.erp.customer.infrastructure.external.wingest.repository.WingestCustomerJpaRepository;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.application.usecase.PaymentMethodError;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.Code;
import com.digalco.erp.shared.infrastructure.external.projection.PaymentMethodProjection;
import com.digalco.erp.shared.infrastructure.external.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Wingest JDBC adapter that implements {@link ErpCustomerGateway}.
 *
 * <h2>Lookup ownership (option B, confirmed)</h2>
 *
 * Two cross-module reference-data lookups happen here, BEFORE the
 * domain-→-entity translation:
 * <ul>
 *   <li>{@link LocatePaymentMethodUseCase} — resolves the Wingest
 *       {@code forpag} code from the operator-typed payment-method
 *       name. <strong>Mandatory:</strong> the customer's payment
 *       method must exist in Wingest's reference table — every
 *       customer carries one.</li>
 *   <li>{@link LocatePostalCodeUseCase} — resolves the Wingest
 *       {@code poblacio} row from the billing-address country +
 *       postal-code pair. <strong>Conditional:</strong> only invoked
 *       when the customer carries a billing address. A customer
 *       without a billing address skips the lookup entirely and
 *       hands {@code null} to the mapper (the future Address phase
 *       will gate the address-row mapping on a non-null
 *       projection).</li>
 * </ul>
 *
 * Both lookups are repeated in the Wingest provider / sales-order /
 * purchase-order adapters (future work). Centralising the lookup
 * orchestration in shared use cases avoids re-implementing the same
 * null/blank guard + {@code Optional} → {@code Result} translation in
 * every adapter. The {@code PostalCodeError} / {@code PaymentMethodError}
 * sealed types carry the typed-error contract across module boundaries.
 *
 * <h2>Error translation</h2>
 *
 * Each adapter translates the use-case error back into the bridge's own
 * result-type ({@link ErrorSincronizacion}). A lookup failure becomes a
 * {@code ValidationError} (HTTP 422) for {@code NotFound} /
 * {@code Validation}; a {@code TechnicalError} stays as
 * {@code TechnicalError} for framework failures to bubble up unchanged.
 *
 * <h2>Current state — read + write + reload wired</h2>
 *
 * Both paths hit the database against the Spring Data repository, and
 * {@link #save} reloads the persisted row before projecting the DTO
 * echoed back to the controller:
 * <ul>
 *   <li>{@link #findByCode} — SELECT by natural PK ({@code codcli}),
 *       maps to a domain {@link Customer} via
 *       {@link CustomerEntityMapper#toDomain}.</li>
 *   <li>{@link #save} — INSERT or UPDATE via Spring Data's
 *       {@code JpaRepository.save(entity)} (which delegates to
 *       {@code EntityManager.merge} for non-null {@code @Id} —
 *       UPSERT semantics), then {@code findById} + {@code toDomain} +
 *       {@code CustomerMapper.toDto} to surface the persisted state.</li>
 * </ul>
 *
 * <p>The reload chain ({@code toDomain} → {@code toDto}) is
 * <strong>intentionally non-validating</strong>: the persisted row may
 * carry legacy values (empty strings in optional columns, sentinel
 * dates like {@code 1900-01-01} in {@code mandatofecfir} /
 * {@code priven} / {@code ultven}) that the validated VO factories
 * would reject. The bypass canonical constructors (ADR-007) accept
 * these values verbatim; the DTO faithfully reproduces whatever the
 * mapper emits. As a side-effect, the returned DTO is content-lossy
 * for fields {@code toDomain} does not yet reverse-map
 * ({@code vatNumber} ↔ {@code cif} country-prefix unmasking, the
 * {@code forpag} → payment-method-name reverse-lookup, full
 * address + contact reconstruction). Those gaps are tracked in the
 * {@code toDomain} Javadoc and will close as a follow-up change.
 */
@Component
@ConditionalOnProperty(name = "erp.customer.adapter", havingValue = "wingest")
public class WingestCustomerGateway implements ErpCustomerGateway {

    private static final Logger log = LoggerFactory.getLogger(WingestCustomerGateway.class);

    /**
     * Wingest caps the number of fixed payment days per customer at 2
     * (the {@code DIAPAG1} / {@code DIAPAG2} columns). The domain allows
     * any size; only Wingest imposes this cap today. A future adapter
     * (Provider, Sales, Purchasing) can set its own limit or accept any
     * size. The guard lives here, NOT in {@code SyncCustomerUseCaseImpl},
     * so the use case stays free of ERP-specific concerns.
     */
    private static final int MAX_DIAPAG_WINGEST = 2;

    /**
     * Wingest's {@code CIF} column is {@code varchar(20)} and the customer's
     * fiscal identifier is load-bearing (verifactu invoices carry it verbatim).
     * The domain is intentionally unbounded (ADR-006 keeps {@code VatNumber}
     * as a transparent carrier) and the mapper MUST NOT truncate, so this
     * adapter is the layer that turns a too-long cif into a clean 422
     * BEFORE the lookup pipeline and the JPA flush. The cap and the
     * composition rule live in {@link CustomerEntityMapper}; the check
     * lives here because the error contract is per-adapter.
     *
     * <p>Per ADR-009 (round-trip field policy) this is the canonical
     * enforcement point for the cif cap. Future round-trip fields (IBAN,
     * BIC) follow the same shape here in the same adapter; derived fields
     * are truncated silently by the mapper and never reach this gate.</p>
     */
    private static final String CIF_TOO_LONG_MESSAGE =
            "El cif del cliente excede los %d caracteres del ERP Externo (tiene %d). "
          + "No se puede truncar el identificador fiscal.";

    private final LocatePostalCodeUseCase locatePostalCodeUseCase;
    private final LocatePaymentMethodUseCase locatePaymentMethodUseCase;
    private final WingestCustomerJpaRepository jpaRepository;

    public WingestCustomerGateway(
            LocatePostalCodeUseCase locatePostalCodeUseCase,
            LocatePaymentMethodUseCase locatePaymentMethodUseCase,
            WingestCustomerJpaRepository jpaRepository) {
        this.locatePostalCodeUseCase = locatePostalCodeUseCase;
        this.locatePaymentMethodUseCase = locatePaymentMethodUseCase;
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Customer> findByCode(Code code) {
        log.debug("findByCode code={}", code.value());
        return jpaRepository.findById(code.value())
                .map(CustomerEntityMapper::toDomain);
    }

    @Override
    @Transactional
    public Result<CustomerDto, ErrorSincronizacion> save(Customer customer) {
        // 0a. Cif length cap (varchar(20) on CustomerEntityIdentification.cif).
        //     Composed via CustomerEntityMapper.resolveCif (ES verbatim, other
        //     countries prefixed with the alpha-2 country code). The check
        //     fires BEFORE the lookup pipeline and the JPA flush so an
        //     over-long cif short-circuits with a clean 422 — never a flush
        //     error, never a truncated identifier. The message intentionally
        //     omits the raw cif value (PII; verifactu concern).
        String cif = CustomerEntityMapper.resolveCif(customer.identification());
        if (cif.length() > CustomerEntityMapper.CIF_MAX) {
            return new Result.Error<>(new ErrorSincronizacion.ValidationError(
                    String.format(CIF_TOO_LONG_MESSAGE,
                            CustomerEntityMapper.CIF_MAX, cif.length())));
        }

        // 0b. NEW (CustomerPaymentMethod refactor): ERP-specific size cap
        //     on payment days. Domain allows any size; Wingest caps at 2.
        int paymentDaysSize = customer.paymentMethod().paymentDays() == null
                ? 0
                : customer.paymentMethod().paymentDays().values().size();
        if (paymentDaysSize > MAX_DIAPAG_WINGEST) {
            return new Result.Error<>(new ErrorSincronizacion.ValidationError(
                    "Wingest sólo soporta hasta " + MAX_DIAPAG_WINGEST
                            + " días de pago (cliente tiene " + paymentDaysSize + ")"));
        }

        // 1. Payment-method lookup — ALWAYS required. The customer carries
        //    a payment method on every sync; without a Wingest-resolved
        //    code we cannot populate FORPAG.
        Result<PaymentMethodProjection, PaymentMethodError> pmResult =
                locatePaymentMethodUseCase.locate(customer.paymentMethod().paymentMethod().value());
        if (pmResult instanceof Result.Error<PaymentMethodProjection, PaymentMethodError> e) {
            return switch (e.cause()) {
                case PaymentMethodError.NotFound n -> new Result.Error<>(
                        new ErrorSincronizacion.ValidationError(
                                "ERP Externo no tiene forma de pago '" + n.name() + "'"));
                case PaymentMethodError.Validation v -> new Result.Error<>(
                        new ErrorSincronizacion.ValidationError(v.message()));
                case PaymentMethodError.Technical t -> new Result.Error<>(
                        new ErrorSincronizacion.TechnicalError(t.message()));
            };
        }
        String forpagCode = ((Result.Ok<PaymentMethodProjection, PaymentMethodError>) pmResult)
                .value().forpag();

        // 2. Postal-code lookup — CONDITIONAL on billingAddress per the
        //    user's Q1 answer. A customer without billingAddress skips the
        //    lookup entirely; the mapper receives null for the future
        //    Address-phase applyAddress(...) call.
        PostalCodeProjection postalProjection = null;
        if (customer.billingAddress() != null) {
            Result<PostalCodeProjection, PostalCodeError> pcResult = locatePostalCodeUseCase.locate(
                    customer.billingAddress().country(),
                    customer.billingAddress().postalCode().value());
            if (pcResult instanceof Result.Error<PostalCodeProjection, PostalCodeError> e) {
                return switch (e.cause()) {
                    case PostalCodeError.NotFound n -> new Result.Error<>(
                            new ErrorSincronizacion.ValidationError(
                                    "ERP Externo no tiene códigos postales para el país '"
                                            + customer.billingAddress().country().code().value() + "'"));
                    case PostalCodeError.Validation v -> new Result.Error<>(
                            new ErrorSincronizacion.ValidationError(v.message()));
                    case PostalCodeError.Technical t -> new Result.Error<>(
                            new ErrorSincronizacion.TechnicalError(t.message()));
                };
            }
            postalProjection =
                    ((Result.Ok<PostalCodeProjection, PostalCodeError>) pcResult).value();
        }

        // 3. Map domain → JPA entity. Phases 1-5 (Identification, Commercial
        //    refactored, Contact, Address, Aggregate scalars) plus the new
        //    PaymentMethod step (Phase 6 of the customer-entity refactor).
        //    When billingAddress is null the mapper receives a null
        //    projection per Phase 2 Q1 and skips applyAddress entirely.
        CustomerEntity entity = CustomerEntityMapper.toEntity(
                customer, forpagCode, postalProjection);

        // 4. Persist. Spring Data's JpaRepository.save delegates to
        //    EntityManager.merge when the @Id is non-null, which gives us
        //    UPSERT semantics: if a row with this codcli exists, it's
        //    UPDATEd with every column set from the freshly mapped entity;
        //    if not, it's INSERTed. The natural-PK design makes this
        //    race-free for single-writer flows (Datom); a future change
        //    can add an explicit findByCode gate if multi-writer conflicts
        //    become a concern.
        log.info("save code={} forpag={} paymentDays={} billingAddress={}",
                customer.identification().code().value(),
                forpagCode,
                paymentDaysSize,
                customer.billingAddress() == null ? "absent" : "present");
        log.debug("mapped entity: {}", entity);
        jpaRepository.save(entity);

        // 5. Reload + project to DTO. The persisted row is fetched back so
        //    the controller echoes what actually landed in the DB (audit
        //    timestamps, defaults, server-side field adjustments) rather
        //    than the input. CustomerEntityMapper.toDomain uses the bypass
        //    canonical constructors (ADR-007) throughout — the reload is
        //    INTENTIONALLY non-validating because legacy / sentinel column
        //    values (empty strings, 1900-01-01 dates, etc.) must survive
        //    the round-trip even when the validated factories would reject
        //    them. The DTO faithfully reproduces whatever the bypass mapper
        //    emits. See CustomerEntityMapper#toDomain Javadoc for the
        //    fields currently mapped vs. left as placeholders.
        Integer code = customer.identification().code().value();
        CustomerEntity reloaded = jpaRepository.findById(code)
                .orElseThrow(() -> new IllegalStateException(
                        "Customer " + code + " missing after save (UPSERT should always leave a row)"));
        Customer domain = CustomerEntityMapper.toDomain(reloaded);
        return new Result.Ok<>(CustomerMapper.toDto(domain));
    }
}
