package com.digalco.erp.provider.infrastructure.erp.wingest.entity;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class ProviderEntityOthersFieldsTest {

    @Test
    void new_provider_entity_others_fields_initialises_with_ddl_defaults() {
        ProviderEntity entity = new ProviderEntity();

        var others = entity.getOthersFields();

        // DDL DEFAULTs — display/audit strings
        assertThat(others.getObs()).isEmpty();
        assertThat(others.getAviso()).isEmpty();
        assertThat(others.getPagweb()).isEmpty();
        assertThat(others.getCodidi()).isEmpty();
        assertThat(others.getCuecon()).isEmpty();
        assertThat(others.getCueconser()).isEmpty();
        assertThat(others.getAcc()).isEmpty();
        assertThat(others.getCodean()).isEmpty();
        assertThat(others.getCondentr()).isEmpty();
        assertThat(others.getHorarioent()).isEmpty();
        assertThat(others.getDesope()).isEmpty();

        // DDL DEFAULTs — boolean flags
        assertThat(others.isBloquear()).isFalse();
        assertThat(others.isNocontab()).isFalse();
        assertThat(others.isObsoleto()).isFalse();
        assertThat(others.isDuarel()).isFalse();
        assertThat(others.isIpnr()).isFalse();
        assertThat(others.isScrap()).isFalse();
        assertThat(others.isProrrata()).isFalse();

        // DDL DEFAULTs — numerics
        assertThat(others.getMincompra()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(others.getCodprofis()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void new_provider_entity_others_fields_stamps_ts_and_comts_with_construction_instant() {
        LocalDateTime before = LocalDateTime.now();
        ProviderEntity entity = new ProviderEntity();
        LocalDateTime after = LocalDateTime.now();

        var others = entity.getOthersFields();

        // Interpretation B (per CustomerEntityOthersFields precedent): the bridge
        // sets explicit audit timestamps; the DDL DEFAULT getdate() is for native
        // Wingest clients. @UpdateTimestamp on comts overrides this on UPDATE.
        assertThat(others.getTs()).isBetween(before, after);
        assertThat(others.getComts()).isBetween(before, after);
    }
}
