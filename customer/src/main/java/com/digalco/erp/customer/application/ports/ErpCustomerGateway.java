package com.digalco.erp.customer.application.ports;

import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.shared.application.ports.TechnicalError;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;

public interface ErpCustomerGateway {

    Result<Customer, TechnicalError> save(
            Customer customer,
            PaymentMethodProjection paymentMethodProjection,
            PostalCodeProjection postalProjection);
}
