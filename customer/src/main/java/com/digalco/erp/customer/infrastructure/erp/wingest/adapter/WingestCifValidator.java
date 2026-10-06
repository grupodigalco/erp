package com.digalco.erp.customer.infrastructure.erp.wingest.adapter;

import com.digalco.erp.customer.application.ports.CifValidatorPort;
import com.digalco.erp.customer.application.usecase.ErrorSincronizacion;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.ColumnResolvers;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@ConditionalOnProperty(name = "erp.customer.adapter", havingValue = "wingest")
public class WingestCifValidator implements CifValidatorPort {

    // Wingest caps CIF at varchar(20) (verifactu carries it verbatim).
    private static final String CIF_TOO_LONG_MESSAGE =
            "El cif del cliente excede los %d caracteres del ERP Externo (tiene %d). "
          + "No se puede truncar el identificador fiscal.";

    @Override
    public Optional<ErrorSincronizacion> validate(Customer customer) {
        String cif = ColumnResolvers.resolveCif(customer.identification());
        if (cif.length() > ColumnResolvers.CIF_MAX) {
            return Optional.of(new ErrorSincronizacion.ValidationError(
                    String.format(CIF_TOO_LONG_MESSAGE,
                            ColumnResolvers.CIF_MAX, cif.length())));
        }
        return Optional.empty();
    }
}