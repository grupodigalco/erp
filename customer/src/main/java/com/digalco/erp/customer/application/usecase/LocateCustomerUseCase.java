package com.digalco.erp.customer.application.usecase;

import com.digalco.erp.customer.application.projection.CustomerReferenceProjection;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;

import java.util.Optional;

public interface LocateCustomerUseCase {

    Optional<CustomerReferenceProjection> locate(Code code);
}
