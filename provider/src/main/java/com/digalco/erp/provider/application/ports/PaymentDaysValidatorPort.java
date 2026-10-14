package com.digalco.erp.provider.application.ports;

import com.digalco.erp.provider.domain.entities.Provider;

import java.util.Optional;

public interface PaymentDaysValidatorPort {

    Optional<ValidationError> validate(Provider provider);
}