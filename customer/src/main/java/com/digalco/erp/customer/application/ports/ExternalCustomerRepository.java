package com.digalco.erp.customer.application.ports;

import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.usecase.ErrorSincronizacion;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.shared.domain.valueobjects.Code;
import com.digalco.erp.shared.result.Result;

import java.util.Optional;

public interface ExternalCustomerRepository {
    Optional<Customer> findByCode(Code code);

    Result<CustomerDto, ErrorSincronizacion> save(Customer customer);
}
