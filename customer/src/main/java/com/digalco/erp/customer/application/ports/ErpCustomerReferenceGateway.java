package com.digalco.erp.customer.application.ports;

import com.digalco.erp.customer.application.projection.CustomerReferenceProjection;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;

import java.util.Optional;

public interface ErpCustomerReferenceGateway {

    Optional<CustomerReferenceProjection> findReferenceByCode(Code code);
}
