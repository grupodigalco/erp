package com.digalco.erp.provider.infrastructure.erp.wingest.adapter;

import com.digalco.erp.provider.application.ports.ValidationError;
import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.provider.infrastructure.erp.wingest.testutil.ProviderMother;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("WingestProviderCifValidator (vendor preflight, proveedo varchar(20))")
class WingestProviderCifValidatorTest {

    private final WingestProviderCifValidator validator = new WingestProviderCifValidator();

    @Nested
    @DisplayName("cif within cap (ES cif = vat, no prefix)")
    class HappyPath {

        @Test
        @DisplayName("ES vat of exactly 20 chars → within cap (happy path)")
        void vat20CharsAtCap_returnsEmpty() {
            Provider provider = aSpanishProvider().withVatNumber("Z".repeat(20)).build();

            Optional<ValidationError> result = validator.validate(provider);

            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("ES vat of 9 chars (B12345678) → within cap, returns empty")
        void vat9CharsBelowCap_returnsEmpty() {
            Provider provider = aSpanishProvider().withVatNumber("B12345678").build();

            Optional<ValidationError> result = validator.validate(provider);

            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("DE vat of 9 chars (146349520) + the 'DE' prefix → within cap, returns empty")
        void deCanonicalVatBelowCap_returnsEmpty() {
            Provider provider = ProviderMother.chgMeridianAg().build();

            Optional<ValidationError> result = validator.validate(provider);

            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("cif exceeding cap → didactical ValidationError (no silent truncate)")
    class OverCap {

        @Test
        @DisplayName("ES vat of 21 chars → ValidationError '...exceeds 20 chars...'")
        void vat21CharsOverCap_returnsValidationError() {
            Provider provider = aSpanishProvider().withVatNumber("X".repeat(21)).build();

            Optional<ValidationError> result = validator.validate(provider);

            assertThat(result).isPresent();
            assertThat(result.get().message())
                    .contains("20")
                    .contains("21");
        }

        @Test
        @DisplayName("PT vat of 19 chars → composed cif of 21 chars → exceeds cap")
        void vatPt19CharComposedOverCap_returnsValidationError() {
            Provider provider = ProviderMother.aValidProvider()
                    .withFiscalCountryCode("PT")
                    .withFiscalCountryName("Portugal")
                    .withResidenceType(ResidenceType.EU)
                    .withIdentificationType(IdentificationType.NIF_IVA)
                    .withVatNumber("Y".repeat(19))
                    .build();

            Optional<ValidationError> result = validator.validate(provider);

            assertThat(result).isPresent();
            assertThat(result.get().message())
                    .contains("21");
        }

        @Test
        @DisplayName("DE vat of 19 chars → composed cif of 21 chars → exceeds cap")
        void vatDe19CharComposedOverCap_returnsValidationError() {
            Provider provider = ProviderMother.chgMeridianAg()
                    .withVatNumber("Y".repeat(19))
                    .build();

            Optional<ValidationError> result = validator.validate(provider);

            assertThat(result).isPresent();
            assertThat(result.get().message())
                    .contains("21");
        }

        @Test
        @DisplayName("error message does NOT echo the raw vat (PII / verifactu)")
        void errorMessageDoesNotEchoRawVat() {
            String vat = "ABCD" + "X".repeat(17);
            Provider provider = aSpanishProvider().withVatNumber(vat).build();

            Optional<ValidationError> result = validator.validate(provider);

            assertThat(result).isPresent();
            assertThat(result.get().message())
                    .doesNotContain(vat)
                    .doesNotContain("ABCD");
        }
    }

    private static ProviderMother aSpanishProvider() {
        return ProviderMother.aValidProvider()
                .withFiscalCountryCode("ES")
                .withFiscalCountryName("España")
                .withResidenceType(ResidenceType.SPAIN)
                .withIdentificationType(IdentificationType.NIF_CIF_NIE);
    }
}
