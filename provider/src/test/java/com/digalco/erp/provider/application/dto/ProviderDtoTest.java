package com.digalco.erp.provider.application.dto;

import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.provider.domain.valueobjects.ProviderType;
import com.digalco.erp.provider.testutil.Provider3366;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ProviderDto.toDomain()")
class ProviderDtoTest {

    // The canonical provider of this file is the real Wingest provider 3366 / CHG-Meridian AG.
    private static ProviderIdentificationDto idDto(String legalName) {
        return new ProviderIdentificationDto(
                Provider3366.CODE, new CountryDto(Provider3366.COUNTRY_CODE, Provider3366.COUNTRY_NAME),
                ResidenceType.EU,
                Provider3366.VAT_NUMBER, IdentificationType.NIF_IVA, PersonType.LEGAL,
                null, BigDecimal.ZERO, false,
                legalName, Provider3366.TRADE_NAME);
    }

    private static ProviderCommercialDto commercialDto() {
        return new ProviderCommercialDto(
                "PROVIDER", "NONE", null,
                TransportType.PAID, null, "EUR");
    }

    private static ProviderPaymentMethodDto paymentMethodDto() {
        return new ProviderPaymentMethodDto(Provider3366.PAYMENT_METHOD_NAME, null, null, null);
    }

    private static ProviderAddressDto addressDto() {
        return new ProviderAddressDto(
                null, Provider3366.STREET, null, null, null,
                Provider3366.CITY, Provider3366.POSTAL_CODE, Provider3366.PROVINCE,
                new CountryDto(Provider3366.COUNTRY_CODE, Provider3366.COUNTRY_NAME));
    }

    private static ProviderContactDto contactDto() {
        return new ProviderContactDto(null, Provider3366.PHONE,
                Provider3366.EMAIL, Provider3366.CONTACT_FIRST_NAME, Provider3366.CONTACT_LAST_NAME);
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
            Provider p = fullDto(Provider3366.LEGAL_NAME).toDomain();
            assertThat(p.identification().legalName().value()).isEqualTo(Provider3366.LEGAL_NAME);
            assertThat(p.identification().code().value()).isEqualTo(Provider3366.CODE);
            assertThat(p.commercial().providerType()).isEqualTo(ProviderType.PROVIDER);
            assertThat(p.paymentMethod().paymentMethod().value()).isEqualTo(Provider3366.PAYMENT_METHOD_NAME);
            assertThat(p.billingAddress()).isNotNull();
            assertThat(p.billingAddress().streetName().value()).isEqualTo(Provider3366.STREET);
            assertThat(p.billingAddress().postalCode().value()).isEqualTo(Provider3366.POSTAL_CODE);
            assertThat(p.contact().phone().subscriberNumber()).isEqualTo(Provider3366.PHONE);
            assertThat(p.contact().phone().prefix())
                    .as("the real provider has no international phone prefix")
                    .isNull();
            assertThat(p.notes()).isEqualTo("VIP");
            assertThat(p.active()).isTrue();
        }

        @Test
        @DisplayName("scalars (registrationDate, notes) are preserved verbatim")
        void scalarsPreserved() {
            Provider p = fullDto(Provider3366.LEGAL_NAME).toDomain();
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
                    idDto(Provider3366.LEGAL_NAME), commercialDto(), paymentMethodDto(),
                    null, contactDto(),
                    LocalDateTime.of(2024, 1, 15, 9, 30), "VIP", true);
            assertThat(d.toDomain().billingAddress()).isNull();
            assertThat(d.toDomain().contact()).isNotNull();
        }

        @Test
        @DisplayName("null contact in DTO cascades to the aggregate as null (no NPE)")
        void nullContact() {
            ProviderDto d = new ProviderDto(
                    idDto(Provider3366.LEGAL_NAME), commercialDto(), paymentMethodDto(),
                    addressDto(), null,
                    LocalDateTime.of(2024, 1, 15, 9, 30), "VIP", true);
            assertThat(d.toDomain().contact()).isNull();
            assertThat(d.toDomain().billingAddress()).isNotNull();
        }

        @Test
        @DisplayName("both nulls simultaneously — aggregate carries both nulls, rest is built")
        void bothNulls() {
            ProviderDto d = new ProviderDto(
                    idDto(Provider3366.LEGAL_NAME), commercialDto(), paymentMethodDto(),
                    null, null,
                    LocalDateTime.of(2024, 1, 15, 9, 30), "VIP", true);
            Provider p = d.toDomain();
            assertThat(p.billingAddress()).isNull();
            assertThat(p.contact()).isNull();
            assertThat(p.identification().code().value()).isEqualTo(Provider3366.CODE);
        }

        @Test
        @DisplayName("a present but all-empty contact DTO cascades to the aggregate as a null contact")
        void emptyContactDto() {
            ProviderDto d = new ProviderDto(
                    idDto(Provider3366.LEGAL_NAME), commercialDto(), paymentMethodDto(),
                    addressDto(), new ProviderContactDto(null, null, null, null, null),
                    LocalDateTime.of(2024, 1, 15, 9, 30), "VIP", true);
            assertThat(d.toDomain().contact())
                    .as("a contact DTO with no data at all normalizes to no contact")
                    .isNull();
        }

        @Test
        @DisplayName("a present contact DTO with placeholder names cascades to the aggregate as a null contact")
        void placeholderContactDto() {
            ProviderDto d = new ProviderDto(
                    idDto(Provider3366.LEGAL_NAME), commercialDto(), paymentMethodDto(),
                    addressDto(), new ProviderContactDto(null, null, null, ".", "-"),
                    LocalDateTime.of(2024, 1, 15, 9, 30), "VIP", true);
            assertThat(d.toDomain().contact())
                    .as("'.' and '-' mean 'not provided' — with nothing else there is no contact")
                    .isNull();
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
