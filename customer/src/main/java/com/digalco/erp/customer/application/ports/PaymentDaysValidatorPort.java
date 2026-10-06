package com.digalco.erp.customer.application.ports;

import com.digalco.erp.customer.domain.entities.Customer;

import java.util.Optional;

public interface PaymentDaysValidatorPort {

    Optional<ValidationError> validate(Customer customer);
}