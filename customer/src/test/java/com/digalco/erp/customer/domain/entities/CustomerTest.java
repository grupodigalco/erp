package com.digalco.erp.customer.domain.entities;

import com.digalco.erp.shared.domain.valueobjects.BillingType;
import com.digalco.erp.customer.domain.valueobjects.CustomerAddress;
import com.digalco.erp.customer.domain.valueobjects.CustomerCommercial;
import com.digalco.erp.customer.domain.valueobjects.CustomerContact;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.Activity;
import com.digalco.erp.shared.domain.valueobjects.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.PersonType;
import com.digalco.erp.customer.domain.valueobjects.RegistrationDate;
import com.digalco.erp.shared.domain.valueobjects.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.TransportType;

import com.digalco.erp.customer.domain.valueobjects.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.DateTime;
import com.digalco.erp.shared.domain.valueobjects.WithholdingRate;
import com.digalco.erp.customer.domain.valueobjects.Activity;
import com.digalco.erp.shared.domain.valueobjects.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.PersonType;
import com.digalco.erp.shared.domain.valueobjects.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.TransportType;
import com.digalco.erp.shared.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.valueobjects.Code;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.LegalName;
import com.digalco.erp.shared.domain.valueobjects.TradeName;
import com.digalco.erp.shared.domain.valueobjects.VatNumber;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the {@link Customer} aggregate root.
 * <p>
 * After the {@code customer_dto_to_domain} change the aggregate accepts
 * four composite VOs ({@link CustomerIdentification},
 * {@link CustomerCommercial}, {@link CustomerAddress},
 * {@link CustomerContact}) plus the scalars {@code registrationDate}
 * (nullable) and {@code notes} (nullable, no length validation). Tests
 * cover happy-path construction and per-VO null rejection (each
 * composite VO is required).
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
                new LegalName("Acme S.L."),
                new TradeName("Acme"),
                new Activity("Empresa"));
    }

    private static CustomerCommercial commercial() {
        return CustomerCommercial.create(
                BillingType.MONTHLY,
                "Recibo 30 días",
                List.of(15, 30),
                new BigDecimal("1500.00"),
                "Cliente Final",
                "Zoca",
                TransportType.PAID,
                "Servicio Normal");
    }

    private static CustomerAddress address() {
        return CustomerAddress.create(
                "CL", "Río Condomiñas", "6", "4º", "E",
                "A Coruña", "15010", "ES");
    }

    private static CustomerContact contact() {
        return new CustomerContact(
                "981123456", "user" + "@" + "example.com",
                "Juan", "Pérez");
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
                    identification(), commercial(), address(), contact(),
                    regDate, "VIP customer", true);
            assertThat(c.identification()).isEqualTo(identification());
            assertThat(c.commercial()).isEqualTo(commercial());
            assertThat(c.billingAddress()).isEqualTo(address());
            assertThat(c.contact()).isEqualTo(contact());
            assertThat(c.registrationDate()).isEqualTo(regDate);
            assertThat(c.notes()).isEqualTo("VIP customer");
        }

        @Test
        @DisplayName("registrationDate and notes may be null (they are scalars)")
        void scalars_nullable() {
            Customer c = Customer.create(
                    identification(), commercial(), address(), contact(),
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
                    null, commercial(), address(), contact(),
                    null, null, true))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("identification"));
        }

        @Test
        @DisplayName("null commercial → InvalidCustomerException(commercial)")
        void nullCommercial_rejected() {
            assertThatThrownBy(() -> Customer.create(
                    identification(), null, address(), contact(),
                    null, null, true))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("commercial"));
        }

        @Test
        @DisplayName("null billingAddress → InvalidCustomerException(billingAddress)")
        void nullBillingAddress_rejected() {
            assertThatThrownBy(() -> Customer.create(
                    identification(), commercial(), null, contact(),
                    null, null, true))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("billingAddress"));
        }

        @Test
        @DisplayName("null contact → InvalidCustomerException(contact)")
        void nullContact_rejected() {
            assertThatThrownBy(() -> Customer.create(
                    identification(), commercial(), address(), null,
                    null, null, true))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("contact"));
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
                    VatRegime.of("R1"), WithholdingRate.of(new BigDecimal("0")),
                    new LegalName("Acme S.A."), new TradeName("Acme"), new Activity("Empresa"));
            CustomerIdentification bId = CustomerIdentification.create(
                    Code.create(42), new Country("PT"), ResidenceType.EU,
                    VatNumber.create(new Country("PT"), "123456789"),
                    IdentificationType.NIF_IVA, PersonType.PHYSICAL,
                    VatRegime.of("S1"), WithholdingRate.of(new BigDecimal("10.00")),
                    new LegalName("Other S.L."), new TradeName("Other"), new Activity("Particular"));
            Customer a = Customer.create(aId, commercial(), address(), contact(), null, null, true);
            Customer b = Customer.create(bId, commercial(), address(), contact(), null, null, true);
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
                    null, null,
                    new LegalName("Acme S.A."), new TradeName("Acme"), new Activity("Empresa"));
            CustomerIdentification idB = CustomerIdentification.create(
                    Code.create(2), new Country("ES"), ResidenceType.SPAIN,
                    VatNumber.create(new Country("ES"), "12345678E"),
                    IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                    null, null,
                    new LegalName("Acme S.A."), new TradeName("Acme"), new Activity("Empresa"));
            Customer a = Customer.create(idA, commercial(), address(), contact(), null, null, true);
            Customer b = Customer.create(idB, commercial(), address(), contact(), null, null, true);
            assertThat(a).isNotEqualTo(b);
        }

        @Test
        @DisplayName("Customer is not equal to null or other types")
        void inequality_otherTypes() {
            Customer c = Customer.create(identification(), commercial(), address(), contact(),
                    null, null, true);
            assertThat(c).isNotEqualTo(null);
            assertThat(c).isNotEqualTo("Customer");
        }
    }
}