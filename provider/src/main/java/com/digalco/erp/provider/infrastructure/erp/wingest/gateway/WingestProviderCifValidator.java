package com.digalco.erp.provider.infrastructure.erp.wingest.gateway;

import com.digalco.erp.provider.application.ports.SyncError;
import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.provider.infrastructure.erp.wingest.mapper.identification.ProviderCifColumnTranslator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@ConditionalOnProperty(name = "erp.provider.adapter", havingValue = "wingest")
public class WingestProviderCifValidator {

    private static final String CIF_TOO_LONG_MESSAGE =
            "El cif del proveedor excede los %d caracteres del ERP Externo (tiene %d). "
          + "No se puede truncar el identificador fiscal.";

    public Optional<SyncError.ValidationError> validate(Provider provider) {
        String cif = ProviderCifColumnTranslator.toColumn(provider.identification());
        if (cif.length() > ProviderCifColumnTranslator.CIF_MAX) {
            return Optional.of(new SyncError.ValidationError(
                    String.format(CIF_TOO_LONG_MESSAGE,
                            ProviderCifColumnTranslator.CIF_MAX, cif.length())));
        }
        return Optional.empty();
    }
}
