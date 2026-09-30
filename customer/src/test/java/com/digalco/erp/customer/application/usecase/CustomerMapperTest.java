package com.digalco.erp.customer.application.usecase;

import com.digalco.erp.customer.application.dto.CustomerAddressDto;
import com.digalco.erp.customer.application.dto.CustomerCommercialDto;
import com.digalco.erp.customer.application.dto.CustomerContactDto;
import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.dto.CustomerIdentificationDto;
import com.digalco.erp.customer.application.dto.CustomerPaymentMethodDto;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.shared.domain.valueobjects.BillingType;
import com.digalco.erp.customer.domain.valueobjects.CustomerAddress;
import com.digalco.erp.customer.domain.valueobjects.CustomerCommercial;
import com.digalco.erp.customer.domain.valueobjects.CustomerContact;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.CustomerPaymentMethod;
import com.digalco.erp.customer.domain.valueobjects.CustomerTypeName;
import com.digalco.erp.customer.domain.valueobjects.CreditRisk;
import com.digalco.erp.customer.domain.valueobjects.RegistrationDate;
import com.digalco.erp.shared.domain.valueobjects.AgentName;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.DateTime;
import com.digalco.erp.shared.domain.valueobjects.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.PaymentDay;
import com.digalco.erp.shared.domain.valueobjects.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.PaymentMethodName;
import com.digalco.erp.shared.domain.valueobjects.PersonType;
import com.digalco.erp.shared.domain.valueobjects.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.TransportType;
import com.digalco.erp.shared.domain.valueobjects.WithholdingRate;
import com.digalco.erp.shared.domain.valueobjects.TradeName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CustomerMapper}.
 * <p>
 * The mapper is a pure static function from {@link CustomerDto} to
 * {@link Customer}; tests cover the two non-trivial branches the spec
 * calls out (tradeName replication, country-code upper-casing) plus
 * the pass-through of scalars.
 */
@DisplayName("CustomerMapper (DTO → domain)")
class CustomerMapperTest {

    private static CustomerIdentificationDto idDto(String tradeName) {
        return new CustomerIdentificationDto(
                1, "es", ResidenceType.SPAIN, "12345678E",
                IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                "R1", new BigDecimal("15.00"),
                false,
                "Acme S.L.", tradeName, List.of("Empresa"));
    }

    private static CustomerCommercialDto commercialDto() {
        return new CustomerCommercialDto(
                BillingType.MONTHLY,
                new BigDecimal("1500.00"),
                "Cliente Final", "Zoca", TransportType.PAID,
                "Servicio Normal");
    }

    private static CustomerPaymentMethodDto paymentMethodDto() {
        return new CustomerPaymentMethodDto(
                "Recibo 30 días",
                List.of(15, 30));
    }

    private static CustomerAddressDto addressDto() {
        return new CustomerAddressDto(
                "CL", "Río Condomiñas", "6", "4º", "E",
                "A Coruña", "15010", "es");
    }

    private static CustomerContactDto contactDto() {
        return new CustomerContactDto(
                "ES", "+34", "981123456",
                "u" + "@" + "example.com",
                "Juan", "Pérez");
    }

    private static CustomerDto dto(String tradeName) {
        return new CustomerDto(
                idDto(tradeName), commercialDto(), paymentMethodDto(),
                addressDto(), contactDto(),
                LocalDateTime.of(2024, 1, 15, 9, 30),
                "VIP", true);
    }

    @Nested
    @DisplayName("tradeName replication")
    class TradeNameReplication {

        @Test
        @DisplayName("null tradeName in DTO is replicated from legalName")
        void nullTradeName_replicatedFromLegalName() {
            Customer c = CustomerMapper.toDomain(dto(null));
            // tradeName is wrapped in TradeName, but its value matches the legal name's value.
            assertThat(c.identification().tradeName().value())
                    .isEqualTo(c.identification().legalName().value());
        }

        @Test
        @DisplayName("non-null tradeName in DTO is preserved verbatim")
        void nonNullTradeName_preserved() {
            Customer c = CustomerMapper.toDomain(dto("Acme Market"));
            assertThat(c.identification().tradeName())
                    .isEqualTo(new TradeName("Acme Market"));
            assertThat(c.identification().tradeName())
                    .isNotEqualTo(c.identification().legalName());
        }
    }

    @Nested
    @DisplayName("country code upper-casing")
    class CountryUpperCasing {

        @Test
        @DisplayName("identification.countryCode 'es' resolves to new Country('ES')")
        void identificationLowerCase_resolvesEs() {
            Customer c = CustomerMapper.toDomain(dto(null));
            assertThat(c.identification().countryCode()).isEqualTo(new Country("ES"));
        }

        @Test
        @DisplayName("addressCountryCode 'es' resolves to new Country('ES')")
        void addressLowerCase_resolvesEs() {
            Customer c = CustomerMapper.toDomain(dto(null));
            assertThat(c.billingAddress().countryCode()).isEqualTo(new Country("ES"));
        }

        @Test
        @DisplayName("Italian customer 'IT' is parsed by the Country VO (the ADR-006 case study)")
        void italianAccepted() {
            CustomerDto d = new CustomerDto(
                    new CustomerIdentificationDto(
                            2, "IT", ResidenceType.EU, "IT12345678901",
                            IdentificationType.NIF_IVA, PersonType.LEGAL,
                            "R1", new BigDecimal("15.00"),
                            false,
                            "Acme IT S.R.L.", "Acme IT", List.of("Empresa")),
                    commercialDto(), paymentMethodDto(),
                    new CustomerAddressDto(
                            "VIA", "Condotti", "1", null, null,
                            "Roma", "00100", "IT"),
                    contactDto(),
                    LocalDateTime.of(2024, 1, 15, 9, 30),
                    "VIP", true);
            Customer c = CustomerMapper.toDomain(d);
            assertThat(c.identification().countryCode()).isEqualTo(new Country("IT"));
            assertThat(c.billingAddress().countryCode()).isEqualTo(new Country("IT"));
        }
    }

    @Nested
    @DisplayName("malformed country handling (closes the 500 path)")
    class MalformedCountry {

        @Test
        @DisplayName("'ITA' raises InvalidCountryException (DomainException) — use case catches it as 422, not 500")
        void invalidCountry_returns422_not500() {
            CustomerDto d = new CustomerDto(
                    new CustomerIdentificationDto(
                            3, "ITA", ResidenceType.EU, "IT12345678901",
                            IdentificationType.NIF_IVA, PersonType.LEGAL,
                            "R1", new BigDecimal("15.00"),
                            false,
                            "Acme IT S.R.L.", "Acme IT", List.of("Empresa")),
                    commercialDto(), paymentMethodDto(),
                    addressDto(),
                    contactDto(),
                    LocalDateTime.of(2024, 1, 15, 9, 30),
                    "VIP", true);
            // The mapper itself throws DomainException (InvalidCountryException)
            // — the use case's catch(DomainException) translates it to 422.
            org.assertj.core.api.Assertions.assertThatThrownBy(() -> CustomerMapper.toDomain(d))
                    .isInstanceOf(com.digalco.erp.shared.domain.exception.InvalidCountryException.class);
        }

        @Test
        @DisplayName("null country in the DTO raises InvalidCountryException (compact-constructor null-guard)")
        void nullCountry_returnsInvalidCountry() {
            CustomerDto d = new CustomerDto(
                    new CustomerIdentificationDto(
                            4, null, ResidenceType.EU, "IT12345678901",
                            IdentificationType.NIF_IVA, PersonType.LEGAL,
                            "R1", new BigDecimal("15.00"),
                            false,
                            "Acme IT S.R.L.", "Acme IT", List.of("Empresa")),
                    commercialDto(), paymentMethodDto(),
                    addressDto(),
                    contactDto(),
                    LocalDateTime.of(2024, 1, 15, 9, 30),
                    "VIP", true);
            org.assertj.core.api.Assertions.assertThatThrownBy(() -> CustomerMapper.toDomain(d))
                    .isInstanceOf(com.digalco.erp.shared.domain.exception.InvalidCountryException.class);
        }
    }

    @Nested
    @DisplayName("scalars pass-through")
    class ScalarsPassThrough {

        @Test
        @DisplayName("registrationDate and notes are preserved verbatim")
        void scalarsPreserved() {
            RegistrationDate regDate = RegistrationDate.of(
                    DateTime.of(LocalDateTime.of(2024, 1, 15, 9, 30)));
            CustomerDto d = new CustomerDto(
                    idDto(null), commercialDto(), paymentMethodDto(),
                    addressDto(), contactDto(),
                    regDate.dateTime().value(), "VIP customer", true);
            Customer c = CustomerMapper.toDomain(d);
            assertThat(c.registrationDate()).isEqualTo(regDate);
            assertThat(c.notes()).isEqualTo("VIP customer");
        }

        @Test
        @DisplayName("null registrationDate and notes are preserved as null")
        void nullScalarsPreserved() {
            CustomerDto d = new CustomerDto(
                    idDto(null), commercialDto(), paymentMethodDto(),
                    addressDto(), contactDto(),
                    null, null, true);
            Customer c = CustomerMapper.toDomain(d);
            assertThat(c.registrationDate()).isNull();
            assertThat(c.notes()).isNull();
        }
    }

    @Nested
    @DisplayName("composite VO content")
    class CompositeVoContent {

        @Test
        @DisplayName("commercial, paymentMethod, address, contact carry every DTO field")
        void everyFieldCarried() {
            Customer c = CustomerMapper.toDomain(dto(null));
            // Commercial — no longer carries paymentMethod / paymentDays.
            assertThat(c.commercial().billingType()).isEqualTo(BillingType.MONTHLY);
            assertThat(c.commercial().creditRisk()).isEqualTo(CreditRisk.of(new BigDecimal("1500.00")));
            assertThat(c.commercial().customerType()).isEqualTo(CustomerTypeName.create("Cliente Final"));
            assertThat(c.commercial().agent()).isEqualTo(AgentName.create("Zoca"));
            assertThat(c.commercial().transportType()).isEqualTo(TransportType.PAID);
            assertThat(c.commercial().shippingService()).isEqualTo(ShippingServiceName.create("Servicio Normal"));
            // PaymentMethod — extracted component.
            assertThat(c.paymentMethod().paymentMethod()).isEqualTo(PaymentMethodName.create("Recibo 30 días"));
            assertThat(c.paymentMethod().paymentDays()).isEqualTo(PaymentDays.of(List.of(15, 30)));
            assertThat(c.paymentMethod().paymentDays().values())
                    .containsExactly(new PaymentDay(15), new PaymentDay(30));
            // Address — primitives from the DTO are now wrapped in their domain VOs.
            assertThat(c.billingAddress().streetName()).isEqualTo(com.digalco.erp.shared.domain.valueobjects.StreetName.create("Río Condomiñas"));
            assertThat(c.billingAddress().streetType().value()).isEqualTo("CL");
            assertThat(c.billingAddress().streetNumber().value()).isEqualTo("6");
            assertThat(c.billingAddress().floor().value()).isEqualTo("4º");
            assertThat(c.billingAddress().apartment().value()).isEqualTo("E");
            assertThat(c.billingAddress().city()).isEqualTo(com.digalco.erp.shared.domain.valueobjects.City.create("A Coruña"));
            assertThat(c.billingAddress().postalCode()).isEqualTo(com.digalco.erp.shared.domain.valueobjects.PostalCode.create("15010"));
            assertThat(c.billingAddress().countryCode()).isEqualTo(new Country("ES"));
            // Contact — primitives from the DTO are now wrapped in their domain VOs.
            assertThat(c.contact().phone()).isEqualTo(com.digalco.erp.shared.domain.valueobjects.PhoneNumber.create(
                    new com.digalco.erp.shared.domain.valueobjects.Country("ES"), "+34", "981123456"));
            assertThat(c.contact().email()).isEqualTo(com.digalco.erp.shared.domain.valueobjects.Email.create(
                    "u" + "@" + "example.com"));
            assertThat(c.contact().contactPersonFirstName().value()).isEqualTo("Juan");
            assertThat(c.contact().contactPersonLastName().value()).isEqualTo("Pérez");
        }
    }

    @Nested
    @DisplayName("paymentMethod extraction")
    class PaymentMethodExtraction {

        @Test
        @DisplayName("unsorted paymentDays in the DTO is sorted ascending by the domain VO")
        void unsortedDays_sortedAscending() {
            CustomerDto d = new CustomerDto(
                    idDto(null), commercialDto(),
                    new CustomerPaymentMethodDto("Recibo 30 días", List.of(30, 5, 15)),
                    addressDto(), contactDto(),
                    LocalDateTime.of(2024, 1, 15, 9, 30),
                    "VIP", true);
            Customer c = CustomerMapper.toDomain(d);
            assertThat(c.paymentMethod().paymentDays().values())
                    .containsExactly(
                            new PaymentDay(5),
                            new PaymentDay(15),
                            new PaymentDay(30));
        }

        @Test
        @DisplayName("empty paymentDays list is accepted (most customers carry no fixed days)")
        void emptyPaymentDays_accepted() {
            CustomerDto d = new CustomerDto(
                    idDto(null), commercialDto(),
                    new CustomerPaymentMethodDto("Recibo 30 días", List.of()),
                    addressDto(), contactDto(),
                    LocalDateTime.of(2024, 1, 15, 9, 30),
                    "VIP", true);
            Customer c = CustomerMapper.toDomain(d);
            assertThat(c.paymentMethod().paymentDays()).isNotNull();
            assertThat(c.paymentMethod().paymentDays().values()).isEmpty();
        }

        @Test
        @DisplayName("null paymentDays list is accepted (customer pays on offset)")
        void nullPaymentDays_accepted() {
            CustomerDto d = new CustomerDto(
                    idDto(null), commercialDto(),
                    new CustomerPaymentMethodDto("Recibo 30 días", null),
                    addressDto(), contactDto(),
                    LocalDateTime.of(2024, 1, 15, 9, 30),
                    "VIP", true);
            Customer c = CustomerMapper.toDomain(d);
            assertThat(c.paymentMethod().paymentDays()).isNull();
        }
    }
}
