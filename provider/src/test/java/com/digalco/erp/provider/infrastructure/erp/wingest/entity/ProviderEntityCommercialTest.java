package com.digalco.erp.provider.infrastructure.erp.wingest.entity;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class ProviderEntityCommercialTest {

    @Test
    void new_provider_entity_commercial_initialises_with_ddl_defaults_and_default_estiso() {
        ProviderEntity entity = new ProviderEntity();

        var commercial = entity.getCommercial();

        assertThat(commercial.getTippor()).isEmpty();
        assertThat(commercial.getTandespro()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(commercial.getTandescom()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(commercial.getCodpun()).isZero();
        // Project rule: estiso is always the Wingest code of the ISO status
        // ("0" = IsoStatus.NONE). Datom never sends a null iso_status, so the
        // bridge always writes the code; the DDL DEFAULT '' is unused.
        // Same pattern as IRPFBASTOT=1.
        assertThat(commercial.getEstiso()).isEqualTo("0");
        assertThat(commercial.isEnvped()).isFalse();
        assertThat(commercial.isTrans()).isFalse();
        assertThat(commercial.isActcom()).isFalse();
        assertThat(commercial.isPunver()).isFalse();
        assertThat(commercial.isAcreedor()).isFalse();
    }
}
