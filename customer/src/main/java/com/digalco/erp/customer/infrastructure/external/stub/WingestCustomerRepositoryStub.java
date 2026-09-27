package com.digalco.erp.customer.infrastructure.external.stub;

import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.ports.ExternalCustomerRepository;
import com.digalco.erp.customer.application.usecase.ErrorSincronizacion;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.shared.domain.valueobjects.Code;
import com.digalco.erp.shared.result.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Test-profile-only stub of {@link ExternalCustomerRepository}. Used when the
 * bridge is run locally with the {@code test} profile and the real Wingest
 * JDBC adapter (deferred per AGENTS.md §6.2 — {@code wingest-customer-adapter}
 * change) is not on the classpath. Lets the controller, the use case and the
 * postal-code lookup all exercise their happy paths from Postman without an
 * MSSQL connection.
 * <p>
 * Always reports a successful save. The value of the returned {@code Result.Ok}
 * is ignored by {@code CustomerController} (the success branch echoes the
 * request DTO via the {@code ResultMapper} {@code okBody} supplier), so
 * {@code null} is returned here for simplicity.
 * <p>
 * The {@code @Profile("test")} guard is what keeps this from leaking into
 * production: outside the {@code test} profile the bean is not created,
 * {@code CustomerConfiguration} stays dormant under its
 * {@code @ConditionalOnBean(ExternalCustomerRepository.class)} guard and the
 * customer module reverts to its deferred-adapter posture (no handler at
 * {@code /api/customers/**}, response is 404 from
 * {@code BasicErrorController}).
 */
@Component
@Profile("test")
public class WingestCustomerRepositoryStub implements ExternalCustomerRepository {

    private static final Logger log = LoggerFactory.getLogger(WingestCustomerRepositoryStub.class);

    @Override
    public Optional<Customer> findByCode(Code code) {
        log.debug("[STUB] findByCode code={}", code.value());
        return Optional.empty();
    }

    @Override
    public Result<CustomerDto, ErrorSincronizacion> save(Customer customer) {
        log.info("[STUB] save code={} legalName={}",
                customer.identification().code().value(),
                customer.identification().legalName().value());
        return new Result.Ok<>(null);
    }
}
