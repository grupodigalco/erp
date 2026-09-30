package com.digalco.erp.customer.application.usecase;

import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.ports.ErpCustomerGateway;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.shared.domain.exception.DomainException;
import com.digalco.erp.shared.result.Result;

import java.util.List;

/**
 * Application-layer use case that synchronises a customer between Datom
 * and the external ERP. Orchestrates two steps:
 * <ol>
 *   <li><strong>Map</strong> — delegates the DTO-to-domain translation to
 *       {@link CustomerMapper}. Any {@link DomainException} thrown by
 *       VO construction is caught and translated to
 *       {@link ErrorSincronizacion.ValidationError} with the original
 *       message.</li>
 *   <li><strong>Persist</strong> — calls
 *       {@link ErpCustomerGateway#save(Customer)} and returns
 *       its {@link Result} unchanged. Gateway errors (NotFound,
 *       TechnicalError) propagate to the controller without rewriting.</li>
 * </ol>
 *
 * <h2>Reference-data lookups and ERP-specific caps live in the adapter</h2>
 *
 * Two kinds of concerns that used to live here have moved to the
 * adapter (option B architecture):
 * <ul>
 *   <li>The payment-method lookup and the postal-code lookup are
 *       injected into the adapter; they surface as
 *       {@link ErrorSincronizacion} when they fail.</li>
 *   <li>The ERP-specific cap on {@code paymentDays.size()} (Wingest
 *       caps at 2 today) is enforced in the adapter, not the domain.
 *       The domain allows any size; other adapters may set their own
 *       cap or accept any size.</li>
 * </ul>
 *
 * <h2>Framework exceptions</h2>
 *
 * Any unchecked framework exception raised by the adapter
 * ({@code DataAccessException} etc.) propagates to Spring's default
 * handler → HTTP 500. A {@code @RestControllerAdvice} mapping them to
 * 503 is deferred (per ADR-006 §4.2).
 *
 * <p>
 * The use case holds no Spring annotations: framework wiring lives in
 * {@code customer/infrastructure/config/CustomerConfiguration}.
 */
public class SyncCustomerUseCaseImpl implements SyncCustomerUseCase {

    private final ErpCustomerGateway gateway;

    public SyncCustomerUseCaseImpl(ErpCustomerGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public Result<CustomerDto, ErrorSincronizacion> execute(CustomerDto dto) {
        // 1. Map: build the domain aggregate. Any DomainException is
        // translated to ValidationError so the controller can surface it
        // as 422.
        final Customer customer;
        try {
            customer = CustomerMapper.toDomain(dto);
        } catch (DomainException ex) {
            return new Result.Error<>(
                    new ErrorSincronizacion.ValidationError(ex.getMessage()));
        }

        // 2. Persist: hand the aggregate to the gateway. Gateway-owned
        // lookups (postal code, payment method) and ERP-specific caps
        // (paymentDays.size()) happen INSIDE the adapter before the mapper
        // runs and surface as Result.error(ErrorSincronizacion.*) when they
        // fail. The use case propagates the result unchanged.
        return gateway.save(customer);
    }
}
