package com.digalco.erp.customer.application.dto;

import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.shared.application.dto.CountryDto;
import com.digalco.erp.shared.domain.valueobjects.temporal.InvalidRegistrationDateException;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("CustomerDto.toDomain()")
class CustomerDtoTest {

    private static CustomerIdentificationDto idDto(String tradeName) {
        return new CustomerIdentificationDto(
                1, new CountryDto("es", "España"), ResidenceType.SPAIN, "12345678E",
                IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                "R1", new BigDecimal("15.00"),
                false,
                "Acme S.L.", tradeName, List.of("Empresa"),
                null);
    }

    private static CustomerCommercialDto commercialDto() {
        return new CustomerCommercialDto(
                BillingType.MONTHLY, new BigDecimal("1500.00"),
                "Cliente Final", "Zoca", TransportType.PAID,
                "Servicio Normal", "EUR");
    }

    private static CustomerPaymentMethodDto paymentMethodDto() {
        return new CustomerPaymentMethodDto("Recibo 30 días", List.of(15, 30), null, null);
    }

    private static CustomerAddressDto addressDto() {
        return new CustomerAddressDto(
                "CL", "Río Condomiñas", "6", "4º", "E",
                "A Coruña", "15010", "A Coruña", new CountryDto("es", "España"));
    }

    private static CustomerContactDto contactDto() {
        return new CustomerContactDto("+34", "981123456",
                "u" + "@" + "example.com", "Juan", "Pérez");
    }

    private static CustomerDto fullDto() {
        return new CustomerDto(
                idDto(null), commercialDto(), paymentMethodDto(),
                addressDto(), contactDto(),
                LocalDateTime.of(2024, 1, 15, 9, 30),
                "VIP", true);
    }

    @Nested
    @DisplayName("top-level composition")
    class TopLevelComposition {

        @Test
        @DisplayName("every DTO sub-component is carried into the domain Customer")
        void everyComponentCarried() {
            Customer c = fullDto().toDomain();
            assertThat(c.identification().legalName().value()).isEqualTo("Acme S.L.");
            assertThat(c.commercial().billingType()).isEqualTo(BillingType.MONTHLY);
            assertThat(c.paymentMethod().paymentMethod().value()).isEqualTo("Recibo 30 días");
            assertThat(c.billingAddress()).isNotNull();
            assertThat(c.contact().phone().subscriberNumber()).isEqualTo("981123456");
            assertThat(c.notes()).isEqualTo("VIP");
            assertThat(c.active()).isTrue();
        }

        @Test
        @DisplayName("scalars (registrationDate, notes) are preserved verbatim")
        void scalarsPreserved() {
            Customer c = fullDto().toDomain();
            assertThat(c.registrationDate().dateTime().value())
                    .isEqualTo(LocalDateTime.of(2024, 1, 15, 9, 30));
            assertThat(c.notes()).isEqualTo("VIP");
        }
    }

    @Nested
    @DisplayName("optional composite VOs (billingAddress + contact) accept null")
    class NullCascading {

        @Test
        @DisplayName("null billingAddress in DTO cascades to the aggregate as null (no NPE)")
        void nullBillingAddress() {
            CustomerDto d = new CustomerDto(
                    idDto(null), commercialDto(), paymentMethodDto(),
                    null, contactDto(),
                    LocalDateTime.of(2024, 1, 15, 9, 30), "VIP", true);
            assertThat(d.toDomain().billingAddress()).isNull();
            assertThat(d.toDomain().contact()).isNotNull();
        }

        @Test
        @DisplayName("null contact in DTO cascades to the aggregate as null (no NPE)")
        void nullContact() {
            CustomerDto d = new CustomerDto(
                    idDto(null), commercialDto(), paymentMethodDto(),
                    addressDto(), null,
                    LocalDateTime.of(2024, 1, 15, 9, 30), "VIP", true);
            assertThat(d.toDomain().contact()).isNull();
            assertThat(d.toDomain().billingAddress()).isNotNull();
        }

        @Test
        @DisplayName("both nulls simultaneously — aggregate carries both nulls, rest is built")
        void bothNulls() {
            CustomerDto d = new CustomerDto(
                    idDto(null), commercialDto(), paymentMethodDto(),
                    null, null,
                    LocalDateTime.of(2024, 1, 15, 9, 30), "VIP", true);
            Customer c = d.toDomain();
            assertThat(c.billingAddress()).isNull();
            assertThat(c.contact()).isNull();
            assertThat(c.identification().code().value()).isEqualTo(1);
        }

        @Test
        @DisplayName("a present but all-empty contact DTO cascades to the aggregate as a null contact")
        void emptyContactDto() {
            CustomerDto d = new CustomerDto(
                    idDto(null), commercialDto(), paymentMethodDto(),
                    addressDto(), new CustomerContactDto(null, null, null, null, null),
                    LocalDateTime.of(2024, 1, 15, 9, 30), "VIP", true);
            assertThat(d.toDomain().contact())
                    .as("a contact DTO with no data at all normalizes to no contact")
                    .isNull();
        }

        @Test
        @DisplayName("a present contact DTO with placeholder names cascades to the aggregate as a null contact")
        void placeholderContactDto() {
            CustomerDto d = new CustomerDto(
                    idDto(null), commercialDto(), paymentMethodDto(),
                    addressDto(), new CustomerContactDto(null, null, null, ".", "-"),
                    LocalDateTime.of(2024, 1, 15, 9, 30), "VIP", true);
            assertThat(d.toDomain().contact())
                    .as("'.' and '-' mean 'not provided' — with nothing else there is no contact")
                    .isNull();
        }
    }

    @Nested
    @DisplayName("required scalars")
    class RequiredScalars {

        @Test
        @DisplayName("null registrationDate in DTO raises InvalidRegistrationDateException (Customer invariant)")
        void nullRegistrationDateRejected() {
            CustomerDto d = new CustomerDto(
                    idDto(null), commercialDto(), paymentMethodDto(),
                    addressDto(), contactDto(),
                    null, null, true);
            assertThatThrownBy(d::toDomain)
                    .isInstanceOf(InvalidRegistrationDateException.class);
        }
    }
}
