package com.digalco.erp.customer.infrastructure.erp.wingest.adapter;

import com.digalco.erp.customer.application.ports.ErpCustomerGateway;
import com.digalco.erp.customer.application.ports.TechnicalError;
import com.digalco.erp.customer.application.projection.CustomerReferenceProjection;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityAddress;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.CustomerEntityMapper;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification.CountryColumnResolver;
import com.digalco.erp.customer.infrastructure.erp.wingest.repository.WingestCustomerJpaRepository;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.application.usecase.PostalCodeProjectionResolver;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;
import com.digalco.erp.shared.result.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Component
@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
public class WingestCustomerGateway implements ErpCustomerGateway {

    private static final Logger log = LoggerFactory.getLogger(WingestCustomerGateway.class);

    private final PostalCodeProjectionResolver postalCodeProjectionResolver;
    private final WingestCustomerJpaRepository jpaRepository;

    public WingestCustomerGateway(
            PostalCodeProjectionResolver postalCodeProjectionResolver,
            WingestCustomerJpaRepository jpaRepository) {
        this.postalCodeProjectionResolver = postalCodeProjectionResolver;
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Customer> findByCode(Code code) {
        log.debug("findByCode code={}", code.value());
        return jpaRepository.findById(code.value())
                .map(entity -> CustomerEntityMapper.toDomain(entity, null, resolveProjection(entity)));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CustomerReferenceProjection> findReferenceByCode(Code code) {
        log.debug("findReferenceByCode code={}", code.value());
        return jpaRepository.findById(code.value())
                .map(entity -> new CustomerReferenceProjection(
                        entity.getCodcli(), entity.getIdentification().getNom()));
    }

    @Override
    @Transactional
    public Result<Customer, TechnicalError> save(
            Customer customer,
            PaymentMethodProjection paymentMethodProjection,
            PostalCodeProjection postalProjection) {
        try {
            CustomerEntity entity = CustomerEntityMapper.toEntity(
                    customer, paymentMethodProjection.paymentMethodCode(), postalProjection);
            jpaRepository.save(entity);

            Integer code = customer.identification().code().value();
            CustomerEntity reloaded = jpaRepository.findById(code)
                    .orElseThrow(() -> new IllegalStateException(
                            "Customer " + code + " missing after save (UPSERT should always leave a row)"));
            return new Result.Ok<>(CustomerEntityMapper.toDomain(reloaded, paymentMethodProjection, postalProjection));
        } catch (DataAccessException ex) {
            return new Result.Error<>(
                    new TechnicalError.PersistenceFailure(ex.getMostSpecificCause().getMessage()));
        }
    }

    private PostalCodeProjection resolveProjection(CustomerEntity entity) {
        CustomerEntityAddress address = entity.getAddress();
        String postalCode = address != null ? MappingUtils.nz(address.getCodpos()) : "";
        return postalCodeProjectionResolver
                .resolve(postalCode, CountryColumnResolver.resolveCountryCode(entity))
                .orElse(null);
    }
}
