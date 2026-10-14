package com.digalco.erp.provider.infrastructure.erp.wingest.gateway;

import com.digalco.erp.provider.application.ports.SyncError;
import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.provider.infrastructure.erp.wingest.testutil.ProviderMother;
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
            Provider provider = ProviderMother.aValidProvider()
                    .withVatNumber("Z".repeat(20))
                    .build();

            Optional<SyncError.ValidationError> result = validator.validate(provider);

            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("ES vat of 9 chars (B12345678) → within cap, returns empty")
        void vat9CharsBelowCap_returnsEmpty() {
            Provider provider = ProviderMother.aValidProvider()
                    .withVatNumber("B12345678")
                    .build();

            Optional<SyncError.ValidationError> result = validator.validate(provider);

            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("cif exceeding cap → didactical ValidationError (no silent truncate)")
    class OverCap {

        @Test
        @DisplayName("ES vat of 21 chars → ValidationError '...exceeds 20 chars...'")
        void vat21CharsOverCap_returnsValidationError() {
            Provider provider = ProviderMother.aValidProvider()
                    .withVatNumber("X".repeat(21))
                    .build();

            Optional<SyncError.ValidationError> result = validator.validate(provider);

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
                    .withVatNumber("Y".repeat(19))
                    .build();

            Optional<SyncError.ValidationError> result = validator.validate(provider);

            assertThat(result).isPresent();
            assertThat(result.get().message())
                    .contains("21");
        }

        @Test
        @DisplayName("error message does NOT echo the raw vat (PII / verifactu)")
        void errorMessageDoesNotEchoRawVat() {
            String vat = "ABCD" + "X".repeat(17);
            Provider provider = ProviderMother.aValidProvider()
                    .withVatNumber(vat)
                    .build();

            Optional<SyncError.ValidationError> result = validator.validate(provider);

            assertThat(result).isPresent();
            assertThat(result.get().message())
                    .doesNotContain(vat)
                    .doesNotContain("ABCD");
        }
    }
}
