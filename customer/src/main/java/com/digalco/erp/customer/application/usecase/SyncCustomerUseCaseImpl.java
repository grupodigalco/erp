package com.digalco.erp.customer.application.usecase;

import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.ports.ExternalCustomerRepository;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.shared.domain.exception.DomainException;
import com.digalco.erp.shared.result.Result;

import java.util.List;

/**
 * Application-layer use case that synchronises a customer between Datom
 * and the external ERP. Orchestrates three steps:
 * <ol>
 *   <li><strong>Guard</strong> — enforces the bridge-policy cap on
 *       {@code paymentDays.size()}; rejects with
 *       {@link ErrorSincronizacion.ValidationError} when violated.</li>
 *   <li><strong>Map</strong> — delegates the DTO-to-domain translation to
 *       {@link CustomerMapper}. Any {@link DomainException} thrown by
 *       VO construction is caught and translated to
 *       {@link ErrorSincronizacion.ValidationError} with the original
 *       message.</li>
 *   <li><strong>Persist</strong> — calls
 *       {@link ExternalCustomerRepository#save(Customer)} and returns
 *       its {@link Result} unchanged. Repository errors (NotFound,
 *       TechnicalError) propagate to the controller without rewriting.</li>
 * </ol>
 * The use case holds no Spring annotations: framework wiring lives in
 * {@code customer/infrastructure/config/CustomerConfiguration}.
 */
public class SyncCustomerUseCaseImpl implements SyncCustomerUseCase {

    /** ERP Externo currently caps fixed payment days per customer. */
    static final int MAX_PAYMENT_DAYS = 2;

    private final ExternalCustomerRepository repository;

    public SyncCustomerUseCaseImpl(ExternalCustomerRepository repository) {
        this.repository = repository;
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

        // 3. Persist: hand the aggregate to the repository and return its
        // Result as-is. Repository-defined errors (NotFound, TechnicalError)
        // propagate to the caller unchanged.
        return repository.save(customer);
    }
}