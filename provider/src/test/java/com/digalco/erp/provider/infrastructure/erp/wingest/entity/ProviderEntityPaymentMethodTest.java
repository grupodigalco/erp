package com.digalco.erp.provider.infrastructure.erp.wingest.entity;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ProviderEntityPaymentMethodTest {

    @Test
    void new_provider_entity_payment_method_initialises_with_ddl_defaults_and_eur_coddiv_sentinel() {
        ProviderEntity entity = new ProviderEntity();

        var pm = entity.getPaymentMethod();

        assertThat(pm.getForpag()).isEmpty();
        assertThat(pm.getDiapag1()).isZero();
        assertThat(pm.getDiapag2()).isZero();
        assertThat(pm.getPripag()).isZero();
        assertThat(pm.getEntpag()).isZero();
        assertThat(pm.getNumpag()).isZero();
        // CODDIV sentinel para EUR (moneda base). '   ' = 3 espacios;
        // el TrimmedStringConverter lo trimea al leer/escribir; el mapper usa
        // ColumnResolvers.resolveCoddiv (EUR → '   ', USD → '002', GBP → '003').
        assertThat(pm.getCoddiv()).isEqualTo("   ");
    }
}
