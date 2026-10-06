package com.digalco.erp.customer.application.ports;

import com.digalco.erp.customer.application.usecase.ErrorSincronizacion;
import com.digalco.erp.customer.domain.entities.Customer;

import java.util.Optional;

public interface PaymentDaysValidatorPort {

    Optional<ErrorSincronizacion> validate(Customer customer);
}