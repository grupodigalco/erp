package com.digalco.erp.provider.infrastructure.erp.wingest.gateway;

import com.digalco.erp.provider.application.ports.SyncError;
import com.digalco.erp.provider.domain.entities.Provider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@ConditionalOnProperty(name = "erp.provider.adapter", havingValue = "wingest")
public class WingestProviderPaymentDaysValidator {

    private static final int MAX_DIAPAG_WINGEST = 2;

    public Optional<SyncError.ValidationError> validate(Provider provider) {
        int size = provider.paymentMethod().paymentDays() == null
                ? 0
                : provider.paymentMethod().paymentDays().values().size();
        if (size > MAX_DIAPAG_WINGEST) {
            return Optional.of(new SyncError.ValidationError(
                    "Wingest sólo soporta hasta " + MAX_DIAPAG_WINGEST
                            + " días de pago (proveedor tiene " + size + ")"));
        }
        return Optional.empty();
    }
}
