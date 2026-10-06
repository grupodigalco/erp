package com.digalco.erp.customer.infrastructure.erp.wingest.adapter;

import com.digalco.erp.customer.application.ports.PaymentDaysValidatorPort;
import com.digalco.erp.customer.application.usecase.ErrorSincronizacion;
import com.digalco.erp.customer.domain.entities.Customer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@ConditionalOnProperty(name = "erp.customer.adapter", havingValue = "wingest")
public class WingestPaymentDaysValidator implements PaymentDaysValidatorPort {

    private static final int MAX_DIAPAG_WINGEST = 2;

    @Override
    public Optional<ErrorSincronizacion> validate(Customer customer) {
        int size = customer.paymentMethod().paymentDays() == null
                ? 0
                : customer.paymentMethod().paymentDays().values().size();
        if (size > MAX_DIAPAG_WINGEST) {
            return Optional.of(new ErrorSincronizacion.ValidationError(
                    "Wingest sólo soporta hasta " + MAX_DIAPAG_WINGEST
                            + " días de pago (cliente tiene " + size + ")"));
        }
        return Optional.empty();
    }
}