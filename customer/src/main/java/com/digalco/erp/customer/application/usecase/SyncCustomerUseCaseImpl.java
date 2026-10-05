package com.digalco.erp.customer.application.usecase;

import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.mapper.CustomerDtoMapper;
import com.digalco.erp.customer.application.ports.ErpCustomerGateway;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.shared.domain.exception.DomainException;
import com.digalco.erp.shared.result.Result;

import java.util.List;

public class SyncCustomerUseCaseImpl implements SyncCustomerUseCase {

    private final ErpCustomerGateway gateway;

    public SyncCustomerUseCaseImpl(ErpCustomerGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public Result<CustomerDto, ErrorSincronizacion> execute(CustomerDto dto) {
        final Customer customer;
        try {
            customer = CustomerDtoMapper.toDomain(dto);
        } catch (DomainException ex) {
            return new Result.Error<>(
                    new ErrorSincronizacion.ValidationError(ex.getMessage()));
        }

        return gateway.save(customer);
    }
}
