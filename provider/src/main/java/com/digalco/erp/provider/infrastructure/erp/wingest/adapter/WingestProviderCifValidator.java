package com.digalco.erp.provider.infrastructure.erp.wingest.adapter;

import com.digalco.erp.provider.application.ports.CifValidatorPort;
import com.digalco.erp.provider.application.ports.ValidationError;
import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.provider.infrastructure.erp.wingest.mapper.ProviderColumnResolvers;
import com.digalco.erp.shared.infrastructure.erp.wingest.mapping.CifColumnTranslator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
public class WingestProviderCifValidator implements CifValidatorPort {

    private static final String CIF_TOO_LONG_MESSAGE =
            "El cif del proveedor excede los %d caracteres del ERP Externo (tiene %d). "
          + "No se puede truncar el identificador fiscal.";

    @Override
    public Optional<ValidationError> validate(Provider provider) {
        String cif = CifColumnTranslator.toColumn(
                provider.identification().vatNumber().value(),
                provider.identification().country().code());
        if (cif.length() > ProviderColumnResolvers.CIF_MAX) {
            return Optional.of(new ValidationError.Generic(
                    String.format(CIF_TOO_LONG_MESSAGE,
                            ProviderColumnResolvers.CIF_MAX, cif.length())));
        }
        return Optional.empty();
    }
}
