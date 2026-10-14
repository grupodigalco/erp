package com.digalco.erp.provider.infrastructure.erp.wingest.entity;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ProviderEntityAddressTest {

    @Test
    void new_provider_entity_address_initialises_with_ddl_defaults() {
        ProviderEntity entity = new ProviderEntity();

        var address = entity.getAddress();

        assertThat(address.getCall1()).isEmpty();
        assertThat(address.getCall2()).isEmpty();
        assertThat(address.getCodpos()).isEmpty();
        assertThat(address.getUsuprop()).isEmpty();
    }
}
