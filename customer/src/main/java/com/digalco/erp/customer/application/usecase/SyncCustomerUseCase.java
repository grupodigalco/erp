package com.digalco.erp.customer.application.usecase;

import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.shared.result.Result;

public interface SyncCustomerUseCase {
    Result<CustomerDto, ErrorSincronizacion> execute(CustomerDto dto);
}
