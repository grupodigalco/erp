package com.digalco.erp.customer.domain.entities;

import com.digalco.erp.shared.domain.valueobjects.BillingType;
import com.digalco.erp.customer.domain.valueobjects.CustomerAddress;
import com.digalco.erp.customer.domain.valueobjects.CustomerCommercial;
import com.digalco.erp.customer.domain.valueobjects.CustomerContact;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.CustomerPaymentMethod;
import com.digalco.erp.customer.domain.valueobjects.Activity;
import com.digalco.erp.shared.domain.valueobjects.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.PersonType;
import com.digalco.erp.customer.domain.valueobjects.RegistrationDate;
import com.digalco.erp.shared.domain.valueobjects.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.TransportType;

import com.digalco.erp.customer.domain.valueobjects.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.DateTime;
import com.digalco.erp.shared.domain.valueobjects.WithholdingRate;
import com.digalco.erp.shared.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.valueobjects.AgentName;
import com.digalco.erp.shared.domain.valueobjects.Code;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.LegalName;
import com.digalco.erp.shared.domain.valueobjects.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.PaymentMethodName;
import com.digalco.erp.shared.domain.valueobjects.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.TradeName;
import com.digalco.erp.shared.domain.valueobjects.VatNumber;
import com.digalco.erp.customer.domain.valueobjects.CreditRisk;
import com.digalco.erp.customer.domain.valueobjects.CustomerTypeName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the {@link Customer} aggregate root.
 * <p>
 * After the {@code customer_dto_to_domain} change the aggregate accepts
 * five composite VOs ({@link CustomerIdentification},
 * {@link CustomerCommercial}, {@link CustomerPaymentMethod},
 * {@link CustomerAddress}, {@link CustomerContact}) plus the scalars
 * {@code registrationDate} (nullable) and {@code notes} (nullable, no
 * length validation). Tests cover happy-path construction and per-VO
 * null rejection (each composite VO is required, except
 * {@code billingAddress}).
 */
@DisplayName("Customer aggregate")
class CustomerTest {

    // --- Valid inner-VO builders ------------------------------------------

    private static CustomerIdentification identification() {
        return CustomerIdentification.create(
                Code.create(1),
                new Country("ES"),
                ResidenceType.SPAIN,
                VatNumber.create(new Country("ES"), "12345678E"),
                IdentificationType.NIF_CIF_NIE,
                PersonType.LEGAL,
                VatRegime.of("R1"),
                WithholdingRate.of(new BigDecimal("15.00")),
                false,
                new LegalName("Acme S.L."),
                new TradeName("Acme"),
                Activity.of(List.of("Empresa")));
    }

    private static CustomerCommercial commercial() {
        return CustomerCommercial.create(
                BillingType.MONTHLY,
                CreditRisk.of(new BigDecimal("1500.00")),
                CustomerTypeName.create("Cliente Final"),
                AgentName.create("Zoca"),
                TransportType.PAID,
                ShippingServiceName.create("Servicio Normal"));
    }

    private static CustomerPaymentMethod paymentMethod() {
        return CustomerPaymentMethod.create(
                PaymentMethodName.create("Recibo 30 días"),
                PaymentDays.of(List.of(15, 30)));
    }

    private static CustomerAddress address() {
        return CustomerAddress.create(
                "CL", "Río Condomiñas", "6", "4º", "E",
                "A Coruña", "15010", "ES");
    }

    private static CustomerContact contact() {
        return CustomerContact.create(
                com.digalco.erp.shared.domain.valueobjects.PhoneNumber.create(
                        new com.digalco.erp.shared.domain.valueobjects.Country("ES"),
                        "+34",
                        "981123456"),
                com.digalco.erp.shared.domain.valueobjects.Email.create(
                        "user" + "@" + "example.com"),
                com.digalco.erp.shared.domain.valueobjects.ContactPersonFirstName.create("Juan"),
                com.digalco.erp.shared.domain.valueobjects.ContactPersonLastName.create("Pérez"));
    }

    // --- Happy path -------------------------------------------------------

    @Nested
    @DisplayName("full factory — happy path")
    class FullFactory {

        @Test
        @DisplayName("create(...) preserves every composite VO and both scalars")
        void create_preservesEverything() {
            RegistrationDate regDate = RegistrationDate.of(
                    DateTime.of(java.time.LocalDateTime.of(2024, 1, 15, 9, 30)));
            Customer c = Customer.create(
                    identification(), commercial(), paymentMethod(),
                    address(), contact(),
                    regDate, "VIP customer", true);
            assertThat(c.identification()).isEqualTo(identification());
            assertThat(c.commercial()).isEqualTo(commercial());
            assertThat(c.paymentMethod()).isEqualTo(paymentMethod());
            assertThat(c.billingAddress()).isEqualTo(address());
            assertThat(c.contact()).isEqualTo(contact());
            assertThat(c.registrationDate()).isEqualTo(regDate);
            assertThat(c.notes()).isEqualTo("VIP customer");
        }

        @Test
        @DisplayName("registrationDate and notes may be null (they are scalars)")
        void scalars_nullable() {
            Customer c = Customer.create(
                    identification(), commercial(), paymentMethod(),
                    address(), contact(),
                    null, null, true);
            assertThat(c.registrationDate()).isNull();
            assertThat(c.notes()).isNull();
        }
    }

    // --- Null rejection ----------------------------------------------------

    @Nested
    @DisplayName("null composite VO rejection")
    class NullVoRejection {

        @Test
        @DisplayName("null identification → InvalidCustomerException(identification)")
        void nullIdentification_rejected() {
            assertThatThrownBy(() -> Customer.create(
                    null, commercial(), paymentMethod(),
                    address(), contact(),
                    null, null, true))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("identification"));
        }

        @Test
        @DisplayName("null commercial → InvalidCustomerException(commercial)")
        void nullCommercial_rejected() {
            assertThatThrownBy(() -> Customer.create(
                    identification(), null, paymentMethod(),
                    address(), contact(),
                    null, null, true))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("commercial"));
        }

        @Test
        @DisplayName("null paymentMethod → InvalidCustomerException(paymentMethod)")
        void nullPaymentMethod_rejected() {
            assertThatThrownBy(() -> Customer.create(
                    identification(), commercial(), null,
                    address(), contact(),
                    null, null, true))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("paymentMethod"));
        }

        @Test
        @DisplayName("null billingAddress is accepted (address is optional at the aggregate level)")
        void nullBillingAddress_accepted() {
            Customer c = Customer.create(
                    identification(), commercial(), paymentMethod(),
                    null, contact(),
                    null, null, true);
            assertThat(c.billingAddress()).isNull();
        }

        @Test
        @DisplayName("null contact is accepted (contact is optional at the aggregate level)")
        void nullContact_accepted() {
            Customer c = Customer.create(
                    identification(), commercial(), paymentMethod(),
                    address(), null,
                    null, null, true);
            assertThat(c.contact()).isNull();
        }
    }

    // --- Equality (still by code) -----------------------------------------

    @Nested
    @DisplayName("equality & accessors")
    class EqualityAndAccessors {

        @Test
        @DisplayName("two Customers with the same code (in their identification) are equal")
        void equality_byCode() {
            CustomerIdentification aId = CustomerIdentification.create(
                    Code.create(42), new Country("ES"), ResidenceType.SPAIN,
                    VatNumber.create(new Country("ES"), "12345678E"),
                    IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                    VatRegime.of("R1"), WithholdingRate.of(new BigDecimal("0")), false,
                    new LegalName("Acme S.A."), new TradeName("Acme"), Activity.of(List.of("Empresa")));
            CustomerIdentification bId = CustomerIdentification.create(
                    Code.create(42), new Country("PT"), ResidenceType.EU,
                    VatNumber.create(new Country("PT"), "123456789"),
                    IdentificationType.NIF_IVA, PersonType.PHYSICAL,
                    VatRegime.of("S1"), WithholdingRate.of(new BigDecimal("10.00")), false,
                    new LegalName("Other S.L."), new TradeName("Other"), Activity.of(List.of("Particular")));
            Customer a = Customer.create(aId, commercial(), paymentMethod(), address(), contact(), null, null, true);
            Customer b = Customer.create(bId, commercial(), paymentMethod(), address(), contact(), null, null, true);
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }

        @Test
        @DisplayName("two Customers with different codes are not equal")
        void inequality_byDifferentCode() {
            CustomerIdentification idA = CustomerIdentification.create(
                    Code.create(1), new Country("ES"), ResidenceType.SPAIN,
                    VatNumber.create(new Country("ES"), "12345678E"),
                    IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                    null, null, false,
                    new LegalName("Acme S.A."), new TradeName("Acme"), Activity.of(List.of("Empresa")));
            CustomerIdentification idB = CustomerIdentification.create(
                    Code.create(2), new Country("ES"), ResidenceType.SPAIN,
                    VatNumber.create(new Country("ES"), "12345678E"),
                    IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                    null, null, false,
                    new LegalName("Acme S.A."), new TradeName("Acme"), Activity.of(List.of("Empresa")));
            Customer a = Customer.create(idA, commercial(), paymentMethod(), address(), contact(), null, null, true);
            Customer b = Customer.create(idB, commercial(), paymentMethod(), address(), contact(), null, null, true);
            assertThat(a).isNotEqualTo(b);
        }

        @Test
        @DisplayName("Customer is not equal to null or other types")
        void inequality_otherTypes() {
            Customer c = Customer.create(identification(), commercial(), paymentMethod(),
                    address(), contact(), null, null, true);
            assertThat(c).isNotEqualTo(null);
            assertThat(c).isNotEqualTo("Customer");
        }
    }

    @Nested
    @DisplayName("bypass construction (new Customer(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new Customer accepts null required sub-VOs verbatim (Entity → Domain bypass)")
        void acceptsNullRequiredSubVOs() {
            Customer c = new Customer(null, null, null, null, null, null, null, true);
            assertThat(c.identification()).isNull();
            assertThat(c.commercial()).isNull();
            assertThat(c.paymentMethod()).isNull();
            assertThat(c.contact()).isNull();
            assertThat(c.billingAddress()).isNull();
            assertThat(c.registrationDate()).isNull();
            assertThat(c.notes()).isNull();
            assertThat(c.active()).isTrue();
        }

        @Test
        @DisplayName("new Customer preserves verbatim — equality still by identification.code()")
        void preservesVerbatimAndEquality() {
            CustomerIdentification id = CustomerIdentification.create(
                    Code.create(7), Country.create("ES"), ResidenceType.SPAIN,
                    VatNumber.create(Country.create("ES"), "12345678E"),
                    IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                    null, null, false,
                    new LegalName("X"), new TradeName("X"), Activity.of(List.of("Empresa")));
            Customer a = new Customer(id, null, null, null, null, null, null, true);
            Customer b = new Customer(id, null, null, null, null, null, null, false);
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }
    }
}
