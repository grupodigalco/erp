package com.digalco.erp.provider.infrastructure.erp.wingest.adapter;

import com.digalco.erp.provider.application.ports.PaymentDaysValidatorPort;
import com.digalco.erp.provider.application.ports.ValidationError;
import com.digalco.erp.provider.domain.entities.Provider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@ConditionalOnProperty(name = "erp.provider.adapter", havingValue = "wingest")
public class WingestProviderPaymentDaysValidator implements PaymentDaysValidatorPort {

    private static final int MAX_DIAPAG_WINGEST = 2;

    @Override
    public Optional<ValidationError> validate(Provider provider) {
        int size = provider.paymentMethod().paymentDays() == null
                ? 0
                : provider.paymentMethod().paymentDays().values().size();
        if (size > MAX_DIAPAG_WINGEST) {
            return Optional.of(new ValidationError.Generic(
                    "Wingest sólo soporta hasta " + MAX_DIAPAG_WINGEST
                            + " días de pago (proveedor tiene " + size + ")"));
        }
        return Optional.empty();
    }
}