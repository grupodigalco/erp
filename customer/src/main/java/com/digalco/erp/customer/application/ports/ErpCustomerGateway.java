package com.digalco.erp.customer.application.ports;

import com.digalco.erp.customer.application.projection.CustomerReferenceProjection;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.result.Result;

import java.util.Optional;

public interface ErpCustomerGateway {
    Optional<Customer> findByCode(Code code);

    Optional<CustomerReferenceProjection> findReferenceByCode(Code code);

    Result<Customer, TechnicalError> save(
            Customer customer,
            PaymentMethodProjection paymentMethodProjection,
            PostalCodeProjection postalProjection);
}