package com.digalco.erp.shared.infrastructure.erp.wingest.identification;

import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CountryCodeResolver (Wingest tipivacl2 + cif → alpha-2 country code)")
class CountryCodeResolverTest {

    private static final Integer NON_SPAIN_TIPIVACL2 = 2;

    @Test
    @DisplayName("null tipivacl2 → 'ES' (Spain by default)")
    void nullTipivacl2_resolvesToSpain() {
        CountryCode code = CountryCodeResolver.resolve(null, "B12345678");

        assertThat(code.value()).isEqualTo("ES");
    }

    @Test
    @DisplayName("tipivacl2 = 1 (Spain) → 'ES' regardless of the cif")
    void spainTipivacl2_resolvesToSpain() {
        CountryCode code = CountryCodeResolver.resolve(1, "B12345678");

        assertThat(code.value()).isEqualTo("ES");
    }

    @Test
    @DisplayName("tipivacl2 = 4 (Canary Islands) → 'ES' (Spanish fiscal territory)")
    void canaryIslandsTipivacl2_resolvesToSpain() {
        CountryCode code = CountryCodeResolver.resolve(4, "B12345678");

        assertThat(code.value()).isEqualTo("ES");
    }

    @Test
    @DisplayName("null cif + non-Spain tipivacl2 → 'ES' (no NPE, falls back to Spain)")
    void nullCif_withNonSpainTipivacl2_resolvesToSpain() {
        CountryCode code = CountryCodeResolver.resolve(NON_SPAIN_TIPIVACL2, null);

        assertThat(code.value()).isEqualTo("ES");
    }

    @Test
    @DisplayName("cif shorter than 2 chars + non-Spain tipivacl2 → 'ES' (too short to host a country prefix)")
    void tooShortCif_withNonSpainTipivacl2_resolvesToSpain() {
        CountryCode code = CountryCodeResolver.resolve(NON_SPAIN_TIPIVACL2, "X");

        assertThat(code.value()).isEqualTo("ES");
    }

    @Test
    @DisplayName("cif 'PT123456789' + non-Spain tipivacl2 → 'PT' (alpha-2 prefix extracted)")
    void ptPrefixedCif_withNonSpainTipivacl2_resolvesToPortugal() {
        CountryCode code = CountryCodeResolver.resolve(NON_SPAIN_TIPIVACL2, "PT123456789");

        assertThat(code.value()).isEqualTo("PT");
    }

    @Test
    @DisplayName("cif 'IT12345678901' + non-Spain tipivacl2 → 'IT' (alpha-2 prefix extracted)")
    void itPrefixedCif_withNonSpainTipivacl2_resolvesToItaly() {
        CountryCode code = CountryCodeResolver.resolve(NON_SPAIN_TIPIVACL2, "IT12345678901");

        assertThat(code.value()).isEqualTo("IT");
    }

    @Test
    @DisplayName("cif 'ES12345678901' + non-Spain tipivacl2 → 'ES' (alpha-2 prefix extracted)")
    void esPrefixedCif_withNonSpainTipivacl2_resolvesToSpain() {
        CountryCode code = CountryCodeResolver.resolve(NON_SPAIN_TIPIVACL2, "ES12345678901");

        assertThat(code.value()).isEqualTo("ES");
    }

    @Test
    @DisplayName("cif '12ABC...' + non-Spain tipivacl2 → 'ES' (no alpha-2 prefix to extract)")
    void nonAlpha2PrefixedCif_withNonSpainTipivacl2_resolvesToSpain() {
        CountryCode code = CountryCodeResolver.resolve(NON_SPAIN_TIPIVACL2, "12ABC12345678");

        assertThat(code.value()).isEqualTo("ES");
    }
}
