package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.commercial;

import com.digalco.erp.provider.domain.valueobjects.ProviderType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ProviderProviderTypeColumnResolver (ProviderType ↔ acreedor — lossy collapse)")
class ProviderProviderTypeColumnResolverTest {

    @Test
    @DisplayName("ProviderType.CREDITOR → acreedor = true")
    void creditor_projects_to_acreedor_true() {
        assertThat(ProviderProviderTypeColumnResolver.toColumn(ProviderType.CREDITOR))
                .as("CREDITOR is the only ProviderType that maps to the column 'acreedor = true'")
                .isTrue();
    }

    @Test
    @DisplayName("ProviderType.PROVIDER → acreedor = false")
    void provider_projects_to_acreedor_false() {
        assertThat(ProviderProviderTypeColumnResolver.toColumn(ProviderType.PROVIDER))
                .as("PROVIDER is the default — acreedor = false")
                .isFalse();
    }

    @Test
    @DisplayName("ProviderType.CARRIER → acreedor = false (lossy collapse documented in provider/docs/provider-entity-non-mapped-columns.md §6)")
    void carrier_projects_to_acreedor_false_lossy_collapse() {
        assertThat(ProviderProviderTypeColumnResolver.toColumn(ProviderType.CARRIER))
                .as("CARRIER is lossy — collapses to PROVIDER's acreedor = false; cannot round-trip back to CARRIER")
                .isFalse();
    }

    @Test
    @DisplayName("acreedor = true → ProviderType.CREDITOR")
    void acreedor_true_returns_CREDITOR() {
        assertThat(ProviderProviderTypeColumnResolver.toDomain(true))
                .isEqualTo(ProviderType.CREDITOR);
    }

    @Test
    @DisplayName("acreedor = false → ProviderType.PROVIDER (CARRIER is unrecoverable — documented)")
    void acreedor_false_returns_PROVIDER() {
        assertThat(ProviderProviderTypeColumnResolver.toDomain(false))
                .as("acreedor = false is ambiguous between PROVIDER and CARRIER — defaults to PROVIDER; CARRIER is unrecoverable")
                .isEqualTo(ProviderType.PROVIDER);
    }

    @Test
    @DisplayName("Only CREDITOR survives a full round-trip; CARRIER and PROVIDER both collapse to PROVIDER on read")
    void only_CREDITOR_round_trips_cleanly() {
        // CREDITOR is the only value that round-trips cleanly:
        for (ProviderType type : ProviderType.values()) {
            boolean acreedor = ProviderProviderTypeColumnResolver.toColumn(type);
            ProviderType back = ProviderProviderTypeColumnResolver.toDomain(acreedor);

            if (type == ProviderType.CREDITOR) {
                assertThat(back)
                        .as("CREDITOR must round-trip cleanly: true → CREDITOR")
                        .isEqualTo(ProviderType.CREDITOR);
            } else {
                assertThat(back)
                        .as("Non-CREDITOR types are lossy: false → PROVIDER; the original type is unrecoverable")
                        .isEqualTo(ProviderType.PROVIDER);
            }
        }
    }
}