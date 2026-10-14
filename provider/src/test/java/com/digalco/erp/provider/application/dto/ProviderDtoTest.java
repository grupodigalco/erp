package com.digalco.erp.provider.application.dto;

import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.provider.domain.valueobjects.IsoStatus;
import com.digalco.erp.provider.domain.valueobjects.ProviderType;
import com.digalco.erp.shared.application.dto.CountryDto;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.name.InvalidNameException;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ProviderDto.toDomain()")
class ProviderDtoTest {

    private static ProviderIdentificationDto idDto(String legalName) {
        return new ProviderIdentificationDto(
                1, new CountryDto("es", "España"), ResidenceType.SPAIN,
                "12345678E", IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                "R1", new BigDecimal("15.00"), false,
                legalName, "Acme");
    }

    private static ProviderCommercialDto commercialDto() {
        return new ProviderCommercialDto(
                ProviderType.PROVIDER, IsoStatus.NONE, "Zoca",
                TransportType.PAID, "Servicio Normal", "EUR");
    }

    private static ProviderPaymentMethodDto paymentMethodDto() {
        return new ProviderPaymentMethodDto("Recibo 30 días", List.of(15, 30), null, null);
    }

    private static ProviderAddressDto addressDto() {
        return new ProviderAddressDto(
                "CL", "Río Condomiñas", "6", "4º", "E",
                "A Coruña", "15010", "A Coruña", new CountryDto("es", "España"));
    }

    private static ProviderContactDto contactDto() {
        return new ProviderContactDto("+34", "981123456",
                "u" + "@" + "example.com", "Juan", "Pérez");
    }

    private static ProviderDto fullDto(String legalName) {
        return new ProviderDto(
                idDto(legalName), commercialDto(), paymentMethodDto(),
                addressDto(), contactDto(),
                LocalDateTime.of(2024, 1, 15, 9, 30),
                "VIP", true);
    }

    @Nested
    @DisplayName("top-level composition")
    class TopLevelComposition {

        @Test
        @DisplayName("every DTO sub-component is carried into the domain Provider")
        void everyComponentCarried() {
            Provider p = fullDto("Acme S.L.").toDomain();
            assertThat(p.identification().legalName().value()).isEqualTo("Acme S.L.");
            assertThat(p.commercial().providerType()).isEqualTo(ProviderType.PROVIDER);
            assertThat(p.paymentMethod().paymentMethod().value()).isEqualTo("Recibo 30 días");
            assertThat(p.billingAddress()).isNotNull();
            assertThat(p.contact().phone().subscriberNumber()).isEqualTo("981123456");
            assertThat(p.notes()).isEqualTo("VIP");
            assertThat(p.active()).isTrue();
        }

        @Test
        @DisplayName("scalars (registrationDate, notes) are preserved verbatim")
        void scalarsPreserved() {
            Provider p = fullDto("Acme S.L.").toDomain();
            assertThat(p.registrationDate().dateTime().value())
                    .isEqualTo(LocalDateTime.of(2024, 1, 15, 9, 30));
            assertThat(p.notes()).isEqualTo("VIP");
        }
    }

    @Nested
    @DisplayName("optional composite VOs (billingAddress + contact) accept null")
    class NullCascading {

        @Test
        @DisplayName("null billingAddress in DTO cascades to the aggregate as null (no NPE)")
        void nullBillingAddress() {
            ProviderDto d = new ProviderDto(
                    idDto("Acme S.L."), commercialDto(), paymentMethodDto(),
                    null, contactDto(),
                    LocalDateTime.of(2024, 1, 15, 9, 30), "VIP", true);
            assertThat(d.toDomain().billingAddress()).isNull();
            assertThat(d.toDomain().contact()).isNotNull();
        }

        @Test
        @DisplayName("null contact in DTO cascades to the aggregate as null (no NPE)")
        void nullContact() {
            ProviderDto d = new ProviderDto(
                    idDto("Acme S.L."), commercialDto(), paymentMethodDto(),
                    addressDto(), null,
                    LocalDateTime.of(2024, 1, 15, 9, 30), "VIP", true);
            assertThat(d.toDomain().contact()).isNull();
            assertThat(d.toDomain().billingAddress()).isNotNull();
        }

        @Test
        @DisplayName("both nulls simultaneously — aggregate carries both nulls, rest is built")
        void bothNulls() {
            ProviderDto d = new ProviderDto(
                    idDto("Acme S.L."), commercialDto(), paymentMethodDto(),
                    null, null,
                    LocalDateTime.of(2024, 1, 15, 9, 30), "VIP", true);
            Provider p = d.toDomain();
            assertThat(p.billingAddress()).isNull();
            assertThat(p.contact()).isNull();
            assertThat(p.identification().code().value()).isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("required scalars and sub-DTO invariants")
    class RequiredScalars {

        @Test
        @DisplayName("blank legalName in nested identification DTO raises InvalidNameException (from ProviderIdentification.create(...))")
        void blankLegalNameRejected() {
            assertThatThrownBy(() -> fullDto("").toDomain())
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("legalName"));
        }
    }
}