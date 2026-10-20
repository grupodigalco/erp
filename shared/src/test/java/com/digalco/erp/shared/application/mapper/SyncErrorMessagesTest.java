package com.digalco.erp.shared.application.mapper;

import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SyncErrorMessages (the texts Datom reads on a failed sync)")
class SyncErrorMessagesTest {

    @Test
    @DisplayName("The missing payment method text names the payment method")
    void paymentMethodNotFound_namesThePaymentMethod() {
        String message = SyncErrorMessages.paymentMethodNotFound("METODO INEXISTENTE");

        assertThat(message).isEqualTo("ERP Externo no tiene forma de pago 'METODO INEXISTENTE'");
    }

    @Test
    @DisplayName("The missing postal codes text names the country code")
    void postalCodeNotFound_namesTheCountryCode() {
        Country country = new Country(CountryCode.SPAIN, "España");

        String message = SyncErrorMessages.postalCodeNotFound(country);

        assertThat(message).isEqualTo("ERP Externo no tiene códigos postales para el país 'ES'");
    }
}
