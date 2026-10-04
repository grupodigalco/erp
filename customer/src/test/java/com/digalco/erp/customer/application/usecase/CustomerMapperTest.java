package com.digalco.erp.customer.application.usecase;

import com.digalco.erp.customer.application.dto.CustomerAddressDto;
import com.digalco.erp.customer.application.dto.CustomerCommercialDto;
import com.digalco.erp.customer.application.dto.CustomerContactDto;
import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.dto.CustomerIdentificationDto;
import com.digalco.erp.customer.application.dto.CustomerPaymentMethodDto;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.customer.domain.valueobjects.Currency;
import com.digalco.erp.shared.application.dto.CountryDto;
import com.digalco.erp.shared.domain.valueobjects.BillingType;
import com.digalco.erp.customer.domain.valueobjects.CreditRisk;
import com.digalco.erp.customer.domain.valueobjects.CustomerTypeName;
import com.digalco.erp.customer.domain.valueobjects.RegistrationDate;
import com.digalco.erp.shared.domain.valueobjects.AgentName;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.CountryCode;
import com.digalco.erp.shared.domain.valueobjects.DateTime;
import com.digalco.erp.shared.domain.valueobjects.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.PaymentDay;
import com.digalco.erp.shared.domain.valueobjects.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.PaymentMethodName;
import com.digalco.erp.shared.domain.valueobjects.PersonType;
import com.digalco.erp.shared.domain.valueobjects.PhoneNumber;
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

@DisplayName("CustomerMapper (DTO → domain)")
class CustomerMapperTest {

    private static CountryDto countryDto(String code, String name) {
        return new CountryDto(code, name);
    }

    private static CustomerIdentificationDto idDto(String tradeName) {
        return new CustomerIdentificationDto(
                1, countryDto("es", "España"), ResidenceType.SPAIN, "12345678E",
                IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                "R1", new BigDecimal("15.00"),
                false,
                "Acme S.L.", tradeName, List.of("Empresa"),
                null);
    }

    private static CustomerCommercialDto commercialDto() {
        return new CustomerCommercialDto(
                BillingType.MONTHLY,
                new BigDecimal("1500.00"),
                "Cliente Final", "Zoca", TransportType.PAID,
                "Servicio Normal",
                Currency.EUR);
    }

    private static CustomerPaymentMethodDto paymentMethodDto() {
        return new CustomerPaymentMethodDto(
                "Recibo 30 días",
                List.of(15, 30),
                null,
                null);
    }

    private static CustomerAddressDto addressDto() {
        return new CustomerAddressDto(
                "CL", "Río Condomiñas", "6", "4º", "E",
                "A Coruña", "15010", "A Coruña", countryDto("es", "España"));
    }

    private static CustomerContactDto contactDto() {
        return new CustomerContactDto(
                "+34", "981123456",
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
    @DisplayName("currency propagation")
    class CurrencyPropagation {

        @Test
        @DisplayName("EUR from DTO propagates through toDomain → commercial.currency()")
        void eurPropagates() {
            Customer c = CustomerMapper.toDomain(dto(null));
            assertThat(c.commercial().currency()).isEqualTo(Currency.EUR);
        }

        @Test
        @DisplayName("USD from DTO propagates through toDomain → commercial.currency()")
        void usdPropagates() {
            CustomerCommercialDto commercialUsd = new CustomerCommercialDto(
                    BillingType.MONTHLY,
                    new BigDecimal("1500.00"),
                    "Cliente Final", "Zoca", TransportType.PAID,
                    "Servicio Normal",
                    Currency.USD);
            CustomerDto d = new CustomerDto(
                    idDto(null), commercialUsd, paymentMethodDto(),
                    addressDto(), contactDto(),
                    LocalDateTime.of(2024, 1, 15, 9, 30),
                    "VIP", true);
            Customer c = CustomerMapper.toDomain(d);
            assertThat(c.commercial().currency()).isEqualTo(Currency.USD);
        }

        @Test
        @DisplayName("GBP from DTO propagates through toDomain → commercial.currency()")
        void gbpPropagates() {
            CustomerCommercialDto commercialGbp = new CustomerCommercialDto(
                    BillingType.MONTHLY,
                    new BigDecimal("1500.00"),
                    "Cliente Final", "Zoca", TransportType.PAID,
                    "Servicio Normal",
                    Currency.GBP);
            CustomerDto d = new CustomerDto(
                    idDto(null), commercialGbp, paymentMethodDto(),
                    addressDto(), contactDto(),
                    LocalDateTime.of(2024, 1, 15, 9, 30),
                    "VIP", true);
            Customer c = CustomerMapper.toDomain(d);
            assertThat(c.commercial().currency()).isEqualTo(Currency.GBP);
        }

        @Test
        @DisplayName("unknown currency code 'JPY' raises InvalidCurrencyException (DomainException → 422, not 500)")
        void unknownCurrencyRejected() {
            org.assertj.core.api.Assertions.assertThatThrownBy(
                    () -> Currency.fromCode("JPY"))
                    .isInstanceOf(com.digalco.erp.customer.domain.exception.InvalidCurrencyException.class)
                    .hasMessageContaining("JPY");
        }
    }

    @Nested
    @DisplayName("currency projection (Domain → DTO)")
    class CurrencyProjection {

        @Test
        @DisplayName("toDto(projection) emits customer.commercial().currency() on the DTO")
        void toDtoPropagatesCurrency() {
            Customer c = CustomerMapper.toDomain(dto(null));   // EUR (default test helper)
            CustomerDto out = CustomerMapper.toDto(c);
            assertThat(out.commercial().currency()).isEqualTo(Currency.EUR);
        }

        @Test
        @DisplayName("round-trip DTO → Domain → DTO preserves the currency field")
        void roundTripPreservesCurrency() {
            CustomerCommercialDto commercialGbp = new CustomerCommercialDto(
                    BillingType.MONTHLY,
                    new BigDecimal("1500.00"),
                    "Cliente Final", "Zoca", TransportType.PAID,
                    "Servicio Normal",
                    Currency.GBP);
            CustomerDto d = new CustomerDto(
                    idDto(null), commercialGbp, paymentMethodDto(),
                    addressDto(), contactDto(),
                    LocalDateTime.of(2024, 1, 15, 9, 30),
                    "VIP", true);
            Customer c = CustomerMapper.toDomain(d);
            CustomerDto roundTripped = CustomerMapper.toDto(c);
            assertThat(roundTripped.commercial().currency()).isEqualTo(Currency.GBP);
        }
    }

    @Nested
    @DisplayName("country code upper-casing")
    class CountryUpperCasing {

        @Test
        @DisplayName("identification.country.countryCode 'es' resolves to Country('ES', 'España')")
        void identificationLowerCase_resolvesEs() {
            Customer c = CustomerMapper.toDomain(dto(null));
            assertThat(c.identification().country())
                    .isEqualTo(Country.create("ES", "España"));
        }

        @Test
        @DisplayName("address.country.countryCode 'es' resolves to Country('ES', 'España')")
        void addressLowerCase_resolvesEs() {
            Customer c = CustomerMapper.toDomain(dto(null));
            assertThat(c.billingAddress().country())
                    .isEqualTo(Country.create("ES", "España"));
        }

        @Test
        @DisplayName("Italian customer 'IT' is parsed by the Country VO (the ADR-006 case study)")
        void italianAccepted() {
            CustomerDto d = new CustomerDto(
                    new CustomerIdentificationDto(
                            2, countryDto("IT", "Italia"), ResidenceType.EU, "IT12345678901",
                            IdentificationType.NIF_IVA, PersonType.LEGAL,
                            "R1", new BigDecimal("15.00"),
                            false,
                            "Acme IT S.R.L.", "Acme IT", List.of("Empresa"),
                            null),
                    commercialDto(), paymentMethodDto(),
                    new CustomerAddressDto(
                            "VIA", "Condotti", "1", null, null,
                            "Roma", "00100", "Roma", countryDto("IT", "Italia")),
                    contactDto(),
                    LocalDateTime.of(2024, 1, 15, 9, 30),
                    "VIP", true);
            Customer c = CustomerMapper.toDomain(d);
            assertThat(c.identification().country())
                    .isEqualTo(Country.create("IT", "Italia"));
            assertThat(c.billingAddress().country())
                    .isEqualTo(Country.create("IT", "Italia"));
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
                            3, countryDto("ITA", "Italia"), ResidenceType.EU, "IT12345678901",
                            IdentificationType.NIF_IVA, PersonType.LEGAL,
                            "R1", new BigDecimal("15.00"),
                            false,
                            "Acme IT S.R.L.", "Acme IT", List.of("Empresa"),
                            null),
                    commercialDto(), paymentMethodDto(),
                    addressDto(),
                    contactDto(),
                    LocalDateTime.of(2024, 1, 15, 9, 30),
                    "VIP", true);
            org.assertj.core.api.Assertions.assertThatThrownBy(() -> CustomerMapper.toDomain(d))
                    .isInstanceOf(com.digalco.erp.shared.domain.exception.InvalidCountryException.class);
        }

        @Test
        @DisplayName("null country code in the DTO raises InvalidCountryException")
        void nullCountryCode_returnsInvalidCountry() {
            CustomerDto d = new CustomerDto(
                    new CustomerIdentificationDto(
                            4, countryDto(null, "España"), ResidenceType.EU, "IT12345678901",
                            IdentificationType.NIF_IVA, PersonType.LEGAL,
                            "R1", new BigDecimal("15.00"),
                            false,
                            "Acme IT S.R.L.", "Acme IT", List.of("Empresa"),
                            null),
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
        @DisplayName("null notes is preserved as null; registrationDate is required (throws InvalidRegistrationDateException)")
        void nullNotesPreserved_registrationDateRequired() {
            CustomerDto d = new CustomerDto(
                    idDto(null), commercialDto(), paymentMethodDto(),
                    addressDto(), contactDto(),
                    null, null, true);
            // registrationDate is required by the domain invariant — the
            // mapper propagates the rejection (InvalidRegistrationDateException
            // with reason="required") up to the use case for 422 mapping.
            org.assertj.core.api.Assertions.assertThatThrownBy(
                    () -> CustomerMapper.toDomain(d))
                    .isInstanceOf(com.digalco.erp.shared.domain.exception.InvalidRegistrationDateException.class)
                    .satisfies(ex -> assertThat(
                            ((com.digalco.erp.shared.domain.exception.InvalidRegistrationDateException) ex).reason())
                            .isEqualTo("required"));
        }
    }

    @Nested
    @DisplayName("composite VO content")
    class CompositeVoContent {

        @Test
        @DisplayName("commercial, paymentMethod, address, contact carry every DTO field")
        void everyFieldCarried() {
            Customer c = CustomerMapper.toDomain(dto(null));
            assertThat(c.commercial().billingType()).isEqualTo(BillingType.MONTHLY);
            assertThat(c.commercial().creditRisk()).isEqualTo(CreditRisk.of(new BigDecimal("1500.00")));
            assertThat(c.commercial().customerType()).isEqualTo(CustomerTypeName.create("Cliente Final"));
            assertThat(c.commercial().agent()).isEqualTo(AgentName.create("Zoca"));
            assertThat(c.commercial().transportType()).isEqualTo(TransportType.PAID);
            assertThat(c.commercial().shippingService()).isEqualTo(ShippingServiceName.create("Servicio Normal"));
            assertThat(c.paymentMethod().paymentMethod()).isEqualTo(PaymentMethodName.create("Recibo 30 días"));
            assertThat(c.paymentMethod().paymentDays()).isEqualTo(PaymentDays.of(List.of(15, 30)));
            assertThat(c.paymentMethod().paymentDays().values())
                    .containsExactly(new PaymentDay(15), new PaymentDay(30));
            assertThat(c.billingAddress().streetName()).isEqualTo(com.digalco.erp.shared.domain.valueobjects.StreetName.create("Río Condomiñas"));
            assertThat(c.billingAddress().streetType().value()).isEqualTo("CL");
            assertThat(c.billingAddress().streetNumber().value()).isEqualTo("6");
            assertThat(c.billingAddress().floor().value()).isEqualTo("4º");
            assertThat(c.billingAddress().apartment().value()).isEqualTo("E");
            assertThat(c.billingAddress().city()).isEqualTo(com.digalco.erp.shared.domain.valueobjects.City.create("A Coruña"));
            assertThat(c.billingAddress().postalCode()).isEqualTo(com.digalco.erp.shared.domain.valueobjects.PostalCode.create("15010"));
            assertThat(c.billingAddress().country()).isEqualTo(Country.create("ES", "España"));
            // PhoneNumber no longer carries country — only prefix + subscriberNumber.
            assertThat(c.contact().phone()).isEqualTo(PhoneNumber.create("+34", "981123456"));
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
                    new CustomerPaymentMethodDto("Recibo 30 días", List.of(30, 5, 15), null, null),
                    addressDto(),
                    new CustomerContactDto("+34", "981123456",
                            "u" + "@" + "example.com", "Juan", "Pérez"),
                    LocalDateTime.of(2024, 1, 15, 9, 30),
                    "VIP", true);
            Customer c = CustomerMapper.toDomain(d);
            assertThat(c.paymentMethod().paymentDays().values())
                    .containsExactly(
                            new PaymentDay(5),
                            new PaymentDay(15),
                            new PaymentDay(30));
        }
    }

    @Nested
    @DisplayName("installment-schedule fields (intervalDays + numberOfPayments)")
    class InstallmentScheduleExtraction {

        @Test
        @DisplayName("'Recibo 30/60 días' → intervalDays=30, numberOfPayments=2")
        void recibo30_60_resolvesInstallmentPair() {
            CustomerDto d = new CustomerDto(
                    idDto(null), commercialDto(),
                    new CustomerPaymentMethodDto("Recibo 30/60 días",
                            null, 30, 2),
                    addressDto(), contactDto(),
                    LocalDateTime.of(2024, 1, 15, 9, 30),
                    "VIP", true);
            Customer c = CustomerMapper.toDomain(d);
            assertThat(c.paymentMethod().intervalDays().value()).isEqualTo(30);
            assertThat(c.paymentMethod().numberOfPayments().value()).isEqualTo(2);
        }

        @Test
        @DisplayName("'Recibo 30 días' → intervalDays=30, numberOfPayments=1")
        void recibo30_resolvesInterval1Count() {
            CustomerDto d = new CustomerDto(
                    idDto(null), commercialDto(),
                    new CustomerPaymentMethodDto("Recibo 30 días",
                            null, 30, 1),
                    addressDto(), contactDto(),
                    LocalDateTime.of(2024, 1, 15, 9, 30),
                    "VIP", true);
            Customer c = CustomerMapper.toDomain(d);
            assertThat(c.paymentMethod().intervalDays().value()).isEqualTo(30);
            assertThat(c.paymentMethod().numberOfPayments().value()).isEqualTo(1);
        }

        @Test
        @DisplayName("intervalDays and numberOfPayments are independently optional (both null preserved)")
        void bothNull_preservedAsNull() {
            CustomerDto d = new CustomerDto(
                    idDto(null), commercialDto(),
                    new CustomerPaymentMethodDto("Contado", null, null, null),
                    addressDto(), contactDto(),
                    LocalDateTime.of(2024, 1, 15, 9, 30),
                    "VIP", true);
            Customer c = CustomerMapper.toDomain(d);
            assertThat(c.paymentMethod().intervalDays()).isNull();
            assertThat(c.paymentMethod().numberOfPayments()).isNull();
        }

        @Test
        @DisplayName("intervalDays out of range → InvalidPaymentIntervalDaysException")
        void intervalDaysOutOfRange_rejected() {
            CustomerDto d = new CustomerDto(
                    idDto(null), commercialDto(),
                    new CustomerPaymentMethodDto("Recibo 30 días", null, 0, 2),
                    addressDto(), contactDto(),
                    LocalDateTime.of(2024, 1, 15, 9, 30),
                    "VIP", true);
            org.assertj.core.api.Assertions.assertThatThrownBy(() -> CustomerMapper.toDomain(d))
                    .isInstanceOf(com.digalco.erp.shared.domain.exception.InvalidPaymentIntervalDaysException.class);
        }

        @Test
        @DisplayName("numberOfPayments out of range → InvalidNumberOfPaymentsException")
        void numberOfPaymentsOutOfRange_rejected() {
            CustomerDto d = new CustomerDto(
                    idDto(null), commercialDto(),
                    new CustomerPaymentMethodDto("Recibo 30 días", null, 30, 1000),
                    addressDto(), contactDto(),
                    LocalDateTime.of(2024, 1, 15, 9, 30),
                    "VIP", true);
            org.assertj.core.api.Assertions.assertThatThrownBy(() -> CustomerMapper.toDomain(d))
                    .isInstanceOf(com.digalco.erp.shared.domain.exception.InvalidNumberOfPaymentsException.class);
        }
    }

    @Nested
    @DisplayName("optional composite VOs (billingAddress + contact) accept null")
    class NullCascading {

        @Test
        @DisplayName("null billingAddress in DTO cascades to the aggregate as null (no NPE)")
        void nullBillingAddress_isAccepted_aggregateCarriesNull() {
            CustomerDto d = new CustomerDto(
                    idDto(null), commercialDto(), paymentMethodDto(),
                    null, contactDto(),
                    LocalDateTime.of(2024, 1, 15, 9, 30),
                    "VIP", true);
            Customer c = CustomerMapper.toDomain(d);
            assertThat(c.billingAddress()).isNull();
            // Sanity: the other optional composite VO is still populated —
            // confirms the null only reached billingAddress, not everything.
            assertThat(c.contact()).isNotNull();
        }

        @Test
        @DisplayName("null contact in DTO cascades to the aggregate as null (no NPE)")
        void nullContact_isAccepted_aggregateCarriesNull() {
            CustomerDto d = new CustomerDto(
                    idDto(null), commercialDto(), paymentMethodDto(),
                    addressDto(), null,
                    LocalDateTime.of(2024, 1, 15, 9, 30),
                    "VIP", true);
            Customer c = CustomerMapper.toDomain(d);
            assertThat(c.contact()).isNull();
            // Sanity: the other optional composite VO is still populated.
            assertThat(c.billingAddress()).isNotNull();
        }

        @Test
        @DisplayName("null billingAddress AND null contact simultaneously: aggregate carries both nulls")
        void nullBoth_simultaneously_isAccepted() {
            CustomerDto d = new CustomerDto(
                    idDto(null), commercialDto(), paymentMethodDto(),
                    null, null,
                    LocalDateTime.of(2024, 1, 15, 9, 30),
                    "VIP", true);
            Customer c = CustomerMapper.toDomain(d);
            assertThat(c.billingAddress()).isNull();
            assertThat(c.contact()).isNull();
            // Sanity: the rest of the aggregate is still built — Customer.create
            // only requires identification/commercial/paymentMethod/registrationDate,
            // so a Customer with two null composites is still a valid aggregate.
            assertThat(c.identification().code().value()).isEqualTo(1);
            assertThat(c.commercial().billingType()).isEqualTo(BillingType.MONTHLY);
        }
    }
}