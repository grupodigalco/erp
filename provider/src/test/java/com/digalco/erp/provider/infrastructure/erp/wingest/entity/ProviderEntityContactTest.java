package com.digalco.erp.provider.infrastructure.erp.wingest.entity;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ProviderEntityContactTest {

    @Test
    void new_provider_entity_contact_initialises_with_ddl_defaults() {
        ProviderEntity entity = new ProviderEntity();

        var contact = entity.getContact();

        assertThat(contact.getTel1()).isEmpty();
        assertThat(contact.getTel2()).isEmpty();
        assertThat(contact.getEmail()).isEmpty();
        assertThat(contact.getPercon()).isEmpty();
    }
}
