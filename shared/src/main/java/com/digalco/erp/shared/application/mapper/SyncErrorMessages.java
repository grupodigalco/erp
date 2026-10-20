package com.digalco.erp.shared.application.mapper;

import com.digalco.erp.shared.domain.valueobjects.geography.Country;

public final class SyncErrorMessages {

    private SyncErrorMessages() {
    }

    public static String paymentMethodNotFound(String name) {
        return "ERP Externo no tiene forma de pago '" + name + "'";
    }

    public static String postalCodeNotFound(Country country) {
        return "ERP Externo no tiene códigos postales para el país '" + country.code().value() + "'";
    }
}
