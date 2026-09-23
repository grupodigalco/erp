package com.digalco.erp.customer.application.usecase;

import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.ports.ExternalCustomerRepository;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.exception.DomainException;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.infrastructure.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;

import java.util.List;

/**
 * Application-layer use case that synchronises a customer between Datom
 * and the external ERP. Orchestrates four steps:
 * <ol>
 *   <li><strong>Guard</strong> — enforces the bridge-policy cap on
 *       {@code paymentDays.size()}; rejects with
 *       {@link ErrorSincronizacion.ValidationError} when violated.</li>
 *   <li><strong>Map</strong> — delegates the DTO-to-domain translation to
 *       {@link CustomerMapper}. Any {@link DomainException} thrown by
 *       VO construction is caught and translated to
 *       {@link ErrorSincronizacion.ValidationError} with the original
 *       message.</li>
 *   <li><strong>LocatePostalCode</strong> (new — ADR-006 §2 #5) — forces a
 *       postal-code lookup against Wingest's {@code poblacio} table for
 *       the billing-address country and postal code. The lookup outcome
 *       is the bridge-side invariant: a successful resolution proves the
 *       country / postal-code pair is deliverable to Wingest; a
 *       {@code NotFound} becomes a {@code ValidationError("ERP Externo
 *       no tiene códigos postales para el país '<X>'")} → HTTP 422 (the
 *       pre-change behaviour was a generic 500 — see ADR-006 §1.1). On
 *       {@code Result.Ok} the projection is discarded; the city is
 *       supplied by Datom.</li>
 *   <li><strong>Persist</strong> — calls
 *       {@link ExternalCustomerRepository#save(Customer)} and returns
 *       its {@link Result} unchanged. Repository errors (NotFound,
 *       TechnicalError) propagate to the controller without rewriting.</li>
 * </ol>
 * Framework exceptions from the postal-code adapter
 * ({@code DataAccessException} etc.) propagate unchecked to Spring's
 * default handler → HTTP 500. A {@code @RestControllerAdvice} mapping
 * them to 503 is deferred (per ADR-006 §4.2).
 * <p>
 * The use case holds no Spring annotations: framework wiring lives in
 * {@code customer/infrastructure/config/CustomerConfiguration}.
 */
public class SyncCustomerUseCaseImpl implements SyncCustomerUseCase {

    /** ERP Externo currently caps fixed payment days per customer. */
    static final int MAX_PAYMENT_DAYS = 2;

    private final ExternalCustomerRepository repository;
    private final LocatePostalCodeUseCase locatePostalCodeUseCase;

    public SyncCustomerUseCaseImpl(
            ExternalCustomerRepository repository,
            LocatePostalCodeUseCase locatePostalCodeUseCase) {
        this.repository = repository;
        this.locatePostalCodeUseCase = locatePostalCodeUseCase;
    }

    @Override
    public Result<CustomerDto, ErrorSincronizacion> execute(CustomerDto dto) {
        // 1. Guard: paymentDays must not exceed the ERP Externo's cap.
        List<Integer> paymentDays = dto.commercial() != null
                ? dto.commercial().paymentDays()
                : null;
        if (paymentDays != null && paymentDays.size() > MAX_PAYMENT_DAYS) {
            return new Result.Error<>(
                    new ErrorSincronizacion.ValidationError(
                            "paymentDays excede máximo (" + MAX_PAYMENT_DAYS + ")"));
        }

        // 2. Map: build the domain aggregate. Any DomainException is
        // translated to ValidationError so the controller can surface it
        // as 422.
        final Customer customer;
        try {
            customer = CustomerMapper.toDomain(dto);
        } catch (DomainException ex) {
            return new Result.Error<>(
                    new ErrorSincronizacion.ValidationError(ex.getMessage()));
        }

        // 2.5. NEW (ADR-006 §2 #5) — mandatory postal-code lookup.
        // The country for the lookup is the billing-address country (per
        // design §9.4 and proposal §2.4). The city supplied by Datom is
        // already valid; we only verify the destination accepts the
        // (country, postal-code) pair.
        Country billingCountry = new Country(dto.billingAddress().addressCountryCode());
        Result<PostalCodeProjection, PostalCodeError> lookup =
                locatePostalCodeUseCase.locate(billingCountry, dto.billingAddress().postalCode());
        if (lookup instanceof Result.Error<PostalCodeProjection, PostalCodeError> e) {
            return switch (e.cause()) {
                case PostalCodeError.NotFound n -> new Result.Error<>(
                        new ErrorSincronizacion.ValidationError(
                                "ERP Externo no tiene códigos postales para el país '"
                                        + billingCountry.code() + "'"));
                case PostalCodeError.Validation v -> new Result.Error<>(
                        new ErrorSincronizacion.ValidationError(v.message()));
                case PostalCodeError.Technical t -> new Result.Error<>(
                        new ErrorSincronizacion.TechnicalError(t.message()));
            };
        }
        // Ok → projection discarded; city comes from Datom.

        // 3. Persist: hand the aggregate to the repository and return its
        // Result as-is. Repository-defined errors (NotFound, TechnicalError)
        // propagate to the caller unchanged.
        return repository.save(customer);
    }
}