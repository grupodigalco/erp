package com.digalco.erp.customer.infrastructure.erp.wingest.adapter;

import com.digalco.erp.customer.application.ports.ErpCustomerGateway;
import com.digalco.erp.customer.application.ports.ErpCustomerReferenceGateway;
import com.digalco.erp.customer.application.projection.CustomerReferenceProjection;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.CustomerEntityMapper;
import com.digalco.erp.customer.infrastructure.erp.wingest.repository.WingestCustomerJpaRepository;
import com.digalco.erp.shared.application.ports.TechnicalError;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.infrastructure.erp.wingest.error.WingestSqlExceptionTranslator;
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
public class WingestCustomerGateway implements ErpCustomerGateway, ErpCustomerReferenceGateway {

    private static final Logger log = LoggerFactory.getLogger(WingestCustomerGateway.class);

    private final WingestCustomerJpaRepository jpaRepository;

    public WingestCustomerGateway(WingestCustomerJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CustomerReferenceProjection> findReferenceByCode(Code code) {
        log.debug("findReferenceByCode code={}", code.value());
        try {
            return jpaRepository.findById(code.value())
                    .map(entity -> new CustomerReferenceProjection(
                            entity.getCodcli(), entity.getIdentification().getNom()));
        } catch (DataAccessException ex) {
            throw WingestSqlExceptionTranslator.technicalFailure("customer.findReferenceByCode", ex);
        }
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
            Optional<CustomerEntity> reloaded = jpaRepository.findById(code);
            if (reloaded.isEmpty()) {
                return new Result.Error<>(WingestSqlExceptionTranslator.persistenceFailure(
                        "customer.save",
                        "Customer " + code + " missing after save (UPSERT should always leave a row)"));
            }
            return new Result.Ok<>(CustomerEntityMapper.toDomain(
                    reloaded.get(), paymentMethodProjection, postalProjection));
        } catch (DataAccessException ex) {
            return new Result.Error<>(WingestSqlExceptionTranslator.handle("customer.save", ex));
        }
    }
}
