package com.digalco.erp.provider.infrastructure.erp.wingest.entity;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class ProviderEntityTest {

    @Test
    void new_provider_entity_initialises_identification_with_ddl_defaults_and_project_rules() {
        ProviderEntity entity = new ProviderEntity();

        assertThat(entity.getCodpro()).isNull();

        var id = entity.getIdentification();

        assertThat(id.getNom()).isEmpty();
        assertThat(id.getCif()).isEmpty();
        assertThat(id.getTipodni()).isEqualTo(1);
        assertThat(id.getTipivacl2()).isEqualTo(1);
        assertThat(id.getTipiva()).isEmpty();
        assertThat(id.getRegiva()).isEmpty();
        assertThat(id.getTanirpf()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(id.getTangasfin()).isEqualByComparingTo(BigDecimal.ZERO);
        // Project rule: IRPFBASTOT and GFINBASTOT are always 1, even though
        // the DDL DEFAULT is 0. The entity constructor mirrors the project
        // rule, not the DDL DEFAULT.
        assertThat(id.getIrpfbastot()).isEqualTo(1);
        assertThat(id.getGfinbastot()).isEqualTo(1);
        assertThat(id.getCodter()).isEmpty();
    }
}
