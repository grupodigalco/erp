package com.digalco.erp.customer.infrastructure.persistence;

import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.ports.ExternalCustomerRepository;
import com.digalco.erp.customer.application.usecase.ErrorSincronizacion;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.shared.domain.valueobjects.Code;
import com.digalco.erp.shared.result.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Stub implementation of {@link ExternalCustomerRepository} used while the
 * real JDBC adapter is not yet wired. Returns {@code Ok(dto)} for every
 * {@code save(...)} so the controller round-trip works end-to-end during
 * smoke tests and local development.
 * <p>
 * Marked {@link Primary} so the real adapter, when it lands, takes
 * precedence over this stub simply by being a regular {@code @Repository}
 * bean (the {@code @Primary} on the stub gives way to the real bean when
 * Spring sees both).
 * <p>
 * <strong>Not</strong> part of the production contract: the JDBC adapter is
 * a separate change.
 */
@Repository
@Primary
@Configuration
public class StubExternalCustomerRepository implements ExternalCustomerRepository {

    private static final Logger log = LoggerFactory.getLogger(StubExternalCustomerRepository.class);

    @Override
    public Optional<Customer> findByCode(Code code) {
        log.warn("[STUB] findByCode({}) — returning empty (no real persistence yet)",
                code.value());
        return Optional.empty();
    }

    @Override
    public Result<CustomerDto, ErrorSincronizacion> save(Customer customer) {
        log.warn("[STUB] save({}) — returning Ok (no real persistence yet)",
                customer.identification().code().value());
        // Echo: build a minimal DTO from the customer. Real persistence
        // would return the persisted DTO from the database; for the stub
        // we just need to satisfy the controller round-trip.
        CustomerDto echoed = new CustomerDto(
                null, null, null, null,
                customer.registrationDate(),
                customer.notes());
        return new Result.Ok<>(echoed);
    }
}