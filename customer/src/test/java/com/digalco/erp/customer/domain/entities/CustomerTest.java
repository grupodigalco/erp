package com.digalco.erp.customer.domain.entities;

import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.customer.domain.valueobjects.CustomerCommercial;
import com.digalco.erp.shared.domain.valueobjects.contact.Contact;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.customer.domain.valueobjects.Activity;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.temporal.RegistrationDate;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;

import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.temporal.DateTime;
import com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate;
import com.digalco.erp.customer.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.name.LegalName;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.identity.VatNumber;
import com.digalco.erp.customer.domain.valueobjects.CreditRisk;
import com.digalco.erp.customer.domain.valueobjects.CustomerTypeName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Customer aggregate")
class CustomerTest {

    // --- Valid inner-VO builders ------------------------------------------

    private static CustomerIdentification identification() {
        return CustomerIdentification.create(
                Code.create(1),
                Country.create("ES", "España"),
                ResidenceType.SPAIN,
                VatNumber.create(new CountryCode("ES"), "12345678E"),
                IdentificationType.NIF_CIF_NIE,
                PersonType.LEGAL,
                VatRegime.of("R1"),
                WithholdingRate.of(new BigDecimal("15.00")),
                false,
                new LegalName("Acme S.L."),
                new TradeName("Acme"),
                Activity.create(List.of("Empresa")),
                null);
    }

    private static CustomerCommercial commercial() {
        return CustomerCommercial.create(
                BillingType.MONTHLY,
                CreditRisk.create(new BigDecimal("1500.00")),
                CustomerTypeName.create("Cliente Final"),
                AgentName.create("Zoca"),
                TransportType.PAID,
                ShippingServiceName.create("Servicio Normal"),
                com.digalco.erp.shared.domain.valueobjects.money.Currency.EUR);
    }

    private static PaymentMethod paymentMethod() {
        return PaymentMethod.create(
                PaymentMethodName.create("Recibo 30 días"),
                PaymentDays.of(List.of(15, 30)),
                null,
                null);
    }

    private static Address address() {
        return Address.create(
                "CL", "Río Condomiñas", "6", "4º", "E",
                "A Coruña", "15010", "A Coruña", "ES", "España");
    }

    private static Contact contact() {
        return Contact.create(
                com.digalco.erp.shared.domain.valueobjects.contact.PhoneNumber.create(
                        "+34",
                        "981123456"),
                com.digalco.erp.shared.domain.valueobjects.contact.Email.create(
                        "user" + "@" + "example.com"),
                com.digalco.erp.shared.domain.valueobjects.name.ContactPersonFirstName.create("Juan"),
                com.digalco.erp.shared.domain.valueobjects.name.ContactPersonLastName.create("Pérez"));
    }

    
    private static RegistrationDate validRegistrationDate() {
        return RegistrationDate.of(
                DateTime.of(java.time.LocalDateTime.of(2024, 1, 15, 9, 30)));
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
        @DisplayName("exposes the invoicing currency through customer.commercial().currency()")
        void exposesCurrencyThroughCommercial() {
            CustomerCommercial withUsd = CustomerCommercial.create(
                    BillingType.MONTHLY,
                    CreditRisk.create(new BigDecimal("1500.00")),
                    CustomerTypeName.create("Cliente Final"),
                    AgentName.create("Zoca"),
                    TransportType.PAID,
                    ShippingServiceName.create("Servicio Normal"),
                    com.digalco.erp.shared.domain.valueobjects.money.Currency.USD);
            Customer c = Customer.create(
                    identification(), withUsd, paymentMethod(),
                    address(), contact(),
                    validRegistrationDate(), null, true);
            assertThat(c.commercial().currency()).isEqualTo(com.digalco.erp.shared.domain.valueobjects.money.Currency.USD);
        }

        @Test
        @DisplayName("notes may be null when registrationDate is present (only notes is nullable)")
        void notes_nullable_when_registrationDate_present() {
            Customer c = Customer.create(
                    identification(), commercial(), paymentMethod(),
                    address(), contact(),
                    validRegistrationDate(), null, true);
            assertThat(c.notes()).isNull();
            assertThat(c.registrationDate()).isNotNull();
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
                    validRegistrationDate(), null, true))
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
                    validRegistrationDate(), null, true))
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
                    validRegistrationDate(), null, true))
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
                    validRegistrationDate(), null, true);
            assertThat(c.billingAddress()).isNull();
        }

        @Test
        @DisplayName("null contact is accepted (contact is optional at the aggregate level)")
        void nullContact_accepted() {
            Customer c = Customer.create(
                    identification(), commercial(), paymentMethod(),
                    address(), null,
                    validRegistrationDate(), null, true);
            assertThat(c.contact()).isNull();
        }

        @Test
        @DisplayName("null registrationDate → InvalidCustomerException(registrationDate)")
        void create_without_registrationDate_throws_InvalidCustomerException() {
            assertThatThrownBy(() -> Customer.create(
                    identification(), commercial(), paymentMethod(),
                    address(), contact(),
                    null, null, true))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("registrationDate"));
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
                    Code.create(42), Country.create("ES", "España"), ResidenceType.SPAIN,
                    VatNumber.create(new CountryCode("ES"), "12345678E"),
                    IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                    VatRegime.of("R1"), WithholdingRate.of(new BigDecimal("0")), false,
                    new LegalName("Acme S.A."), new TradeName("Acme"), Activity.create(List.of("Empresa")),
                    null);
            CustomerIdentification bId = CustomerIdentification.create(
                    Code.create(42), Country.create("PT", "Portugal"), ResidenceType.EU,
                    VatNumber.create(new CountryCode("PT"), "123456789"),
                    IdentificationType.NIF_IVA, PersonType.PHYSICAL,
                    VatRegime.of("S1"), WithholdingRate.of(new BigDecimal("10.00")), false,
                    new LegalName("Other S.L."), new TradeName("Other"), Activity.create(List.of("Particular")),
                    null);
            Customer a = Customer.create(aId, commercial(), paymentMethod(), address(), contact(), validRegistrationDate(), null, true);
            Customer b = Customer.create(bId, commercial(), paymentMethod(), address(), contact(), validRegistrationDate(), null, true);
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }

        @Test
        @DisplayName("two Customers with different codes are not equal")
        void inequality_byDifferentCode() {
            CustomerIdentification idA = CustomerIdentification.create(
                    Code.create(1), Country.create("ES", "España"), ResidenceType.SPAIN,
                    VatNumber.create(new CountryCode("ES"), "12345678E"),
                    IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                    null, null, false,
                    new LegalName("Acme S.A."), new TradeName("Acme"), Activity.create(List.of("Empresa")),
                    null);
            CustomerIdentification idB = CustomerIdentification.create(
                    Code.create(2), Country.create("ES", "España"), ResidenceType.SPAIN,
                    VatNumber.create(new CountryCode("ES"), "12345678E"),
                    IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                    null, null, false,
                    new LegalName("Acme S.A."), new TradeName("Acme"), Activity.create(List.of("Empresa")),
                    null);
            Customer a = Customer.create(idA, commercial(), paymentMethod(), address(), contact(), validRegistrationDate(), null, true);
            Customer b = Customer.create(idB, commercial(), paymentMethod(), address(), contact(), validRegistrationDate(), null, true);
            assertThat(a).isNotEqualTo(b);
        }

        @Test
        @DisplayName("Customer is not equal to null or other types")
        void inequality_otherTypes() {
            Customer c = Customer.create(identification(), commercial(), paymentMethod(),
                    address(), contact(), validRegistrationDate(), null, true);
            assertThat(c).isNotEqualTo(null);
            assertThat(c).isNotEqualTo("Customer");
        }

        @Test
        @DisplayName("toString() returns a Customer{key=values, ...} string with all fields")
        void toString_containsAllFields() {
            Customer c = Customer.create(identification(), commercial(), paymentMethod(),
                    address(), contact(), validRegistrationDate(), "VIP customer", true);
            String s = c.toString();
            assertThat(s).startsWith("Customer{");
            assertThat(s).endsWith("}");
            assertThat(s).contains("code=1");
            assertThat(s).contains("legalName=Acme S.L.");
            assertThat(s).contains("tradeName=Acme");
            assertThat(s).contains("vatNumber=12345678E");
            assertThat(s).contains("billingType=MONTHLY");
            assertThat(s).contains("paymentMethod=Recibo 30 días");
            assertThat(s).contains("active=true");
        }
    }

    @Nested
    @DisplayName("null-safety of the identity accessors")
    class NullSafety {

        @Test
        @DisplayName("toString() on a bypass instance without identification does not throw")
        void toString_doesNotThrowWithoutIdentification() {
            Customer c = new Customer(null, null, null, null, null, null, null, true);
            assertThat(c.toString()).startsWith("Customer{");
        }

        @Test
        @DisplayName("equals() on a bypass instance without identification does not throw")
        void equals_doesNotThrowWithoutIdentification() {
            Customer a = new Customer(null, null, null, null, null, null, null, true);
            Customer b = new Customer(null, null, null, null, null, null, null, false);
            assertThat(a).isEqualTo(b);
        }

        @Test
        @DisplayName("hashCode() on a bypass instance without identification does not throw")
        void hashCode_doesNotThrowWithoutIdentification() {
            Customer a = new Customer(null, null, null, null, null, null, null, true);
            Customer b = new Customer(null, null, null, null, null, null, null, false);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }

        @Test
        @DisplayName("a bypass instance without identification is not equal to a customer with a code")
        void bypassWithoutIdentification_differsFromCustomerWithCode() {
            Customer withoutId = new Customer(null, null, null, null, null, null, null, true);
            Customer withId = new Customer(identification(), null, null, null, null, null, null, true);
            assertThat(withoutId).isNotEqualTo(withId);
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
                    Code.create(7), Country.create("ES", "España"), ResidenceType.SPAIN,
                    VatNumber.create(new CountryCode("ES"), "12345678E"),
                    IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                    null, null, false,
                    new LegalName("X"), new TradeName("X"), Activity.create(List.of("Empresa")),
                    null);
            Customer a = new Customer(id, null, null, null, null, null, null, true);
            Customer b = new Customer(id, null, null, null, null, null, null, false);
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }
    }
}