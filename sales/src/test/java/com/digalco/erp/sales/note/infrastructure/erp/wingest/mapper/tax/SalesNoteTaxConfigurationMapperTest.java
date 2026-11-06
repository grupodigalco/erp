package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.tax;

import com.digalco.erp.sales.note.domain.valueobjects.TaxConfiguration;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityTaxConfiguration;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SalesNoteTaxConfigurationMapper (the tax block of albfacca <-> TaxConfiguration)")
class SalesNoteTaxConfigurationMapperTest {

    @Nested
    @DisplayName("read path (REGIVA -> VatRegime)")
    class ReadPath {

        @Test
        @DisplayName("REGIVA 'R1' rehydrates the regime with the code 'R1'")
        void regiva_R1_rehydratesTheRegime() {
            TaxConfiguration configuration = SalesNoteTaxConfigurationMapper.toDomain(aTaxConfiguration("R1"), null);

            assertThat(configuration.vatRegime().code()).isEqualTo("R1");
        }

        @Test
        @DisplayName("REGIVA 'r1' rehydrates the canonical code 'R1' (the case is normalised)")
        void regiva_lowercase_rehydratesTheCanonicalCode() {
            TaxConfiguration configuration = SalesNoteTaxConfigurationMapper.toDomain(aTaxConfiguration("r1"), null);

            assertThat(configuration.vatRegime().code()).isEqualTo("R1");
        }

        @Test
        @DisplayName("REGIVA '' rehydrates no regime (the column default is empty)")
        void regiva_empty_rehydratesNoRegime() {
            TaxConfiguration configuration = SalesNoteTaxConfigurationMapper.toDomain(aTaxConfiguration(""), null);

            assertThat(configuration.vatRegime()).isNull();
        }

        @Test
        @DisplayName("REGIVA null rehydrates no regime")
        void regiva_null_rehydratesNoRegime() {
            TaxConfiguration configuration = SalesNoteTaxConfigurationMapper.toDomain(aTaxConfiguration(null), null);

            assertThat(configuration.vatRegime()).isNull();
        }

        @Test
        @DisplayName("a malformed REGIVA ('R12') degrades to no regime instead of failing the read")
        void regiva_malformed_degradesToNoRegime() {
            TaxConfiguration configuration = SalesNoteTaxConfigurationMapper.toDomain(aTaxConfiguration("R12"), null);

            assertThat(configuration.vatRegime()).isNull();
        }

        @Test
        @DisplayName("an unknown catalogue entry ('XX') rehydrates its own code: the catalogue is open")
        void regiva_unknownCatalogueEntry_rehydratesItsCode() {
            TaxConfiguration configuration = SalesNoteTaxConfigurationMapper.toDomain(aTaxConfiguration("XX"), null);

            assertThat(configuration.vatRegime().code()).isEqualTo("XX");
        }

        @Test
        @DisplayName("the VAT rates are still rehydrated from the tramos of the tax block")
        void vatRates_rehydratedFromTheTramos() {
            TaxConfiguration configuration = SalesNoteTaxConfigurationMapper.toDomain(aTaxConfiguration("R1"), null);

            assertThat(configuration.rateFor(ProductVatType.STANDARD).value()).isEqualByComparingTo("21.00");
            assertThat(configuration.rateFor(ProductVatType.REDUCED).value()).isEqualByComparingTo("10.00");
        }
    }

    private static SalesNoteEntityTaxConfiguration aTaxConfiguration(String regiva) {
        SalesNoteEntityTaxConfiguration configuration = new SalesNoteEntityTaxConfiguration();
        configuration.setRegiva(regiva);
        configuration.setTpciva1(new BigDecimal("21.000"));
        configuration.setTpciva2(new BigDecimal("10.000"));
        return configuration;
    }
}
