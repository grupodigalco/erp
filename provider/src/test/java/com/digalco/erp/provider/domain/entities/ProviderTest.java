package com.digalco.erp.provider.domain.entities;

import com.digalco.erp.provider.domain.exception.InvalidProviderException;
import com.digalco.erp.provider.domain.valueobjects.IsoStatus;
import com.digalco.erp.provider.domain.valueobjects.ProviderCommercial;
import com.digalco.erp.provider.domain.valueobjects.ProviderIdentification;
import com.digalco.erp.provider.domain.valueobjects.ProviderType;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.contact.Contact;
import com.digalco.erp.shared.domain.valueobjects.contact.Email;
import com.digalco.erp.shared.domain.valueobjects.contact.PhoneNumber;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.identity.VatNumber;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonLastName;
import com.digalco.erp.shared.domain.valueobjects.name.LegalName;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.payment.Currency;
import com.digalco.erp.shared.domain.valueobjects.payment.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.domain.valueobjects.tax.FinancialExpenseRate;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.temporal.DateTime;
import com.digalco.erp.shared.domain.valueobjects.temporal.RegistrationDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Provider aggregate")
class ProviderTest {

    // --- Valid inner-VO builders ------------------------------------------

    private static ProviderIdentification identification() {
        return ProviderIdentification.create(
                Code.create(1),
                Country.create("ES", "España"),
                ResidenceType.SPAIN,
                VatNumber.create(new CountryCode("ES"), "12345678E"),
                IdentificationType.NIF_CIF_NIE,
                PersonType.LEGAL,
                VatRegime.of("R1"),
                FinancialExpenseRate.of(new BigDecimal("15.00")),
                false,
                new LegalName("Acme Proveedor S.L."),
                new TradeName("Acme"));
    }

    private static ProviderCommercial commercial() {
        return ProviderCommercial.create(
                ProviderType.PROVIDER,
                IsoStatus.NONE,
                AgentName.create("Zoca"),
                TransportType.PAID,
                ShippingServiceName.create("Servicio Normal"),
                Currency.EUR);
    }

    private static PaymentMethod paymentMethod() {
        return PaymentMethod.create(
                PaymentMethodName.create("Recibo 30 días"),
                PaymentDays.of(java.util.List.of(15, 30)),
                PaymentIntervalDays.create(30),
                NumberOfPayments.create(2));
    }

    private static Address address() {
        return Address.create(
                "CL", "Río Condomiñas", "6", "4º", "E",
                "A Coruña", "15010", "A Coruña", "ES", "España");
    }

    private static Contact contact() {
        return Contact.create(
                PhoneNumber.create("+34", "981123456"),
                Email.create("user" + "@" + "example.com"),
                ContactPersonFirstName.create("Juan"),
                ContactPersonLastName.create("Pérez"));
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
            RegistrationDate regDate = validRegistrationDate();
            Provider p = Provider.create(
                    identification(), commercial(), paymentMethod(),
                    address(), contact(),
                    regDate, "VIP supplier", true);
            assertThat(p.identification()).isEqualTo(identification());
            assertThat(p.commercial()).isEqualTo(commercial());
            assertThat(p.paymentMethod()).isEqualTo(paymentMethod());
            assertThat(p.billingAddress()).isEqualTo(address());
            assertThat(p.contact()).isEqualTo(contact());
            assertThat(p.registrationDate()).isEqualTo(regDate);
            assertThat(p.notes()).isEqualTo("VIP supplier");
        }

        @Test
        @DisplayName("exposes the invoicing currency through provider.commercial().currency()")
        void exposesCurrencyThroughCommercial() {
            ProviderCommercial withUsd = ProviderCommercial.create(
                    ProviderType.PROVIDER,
                    IsoStatus.NONE,
                    AgentName.create("Zoca"),
                    TransportType.PAID,
                    ShippingServiceName.create("Servicio Normal"),
                    Currency.USD);
            Provider p = Provider.create(
                    identification(), withUsd, paymentMethod(),
                    address(), contact(),
                    validRegistrationDate(), null, true);
            assertThat(p.commercial().currency()).isEqualTo(Currency.USD);
        }

        @Test
        @DisplayName("notes may be null when registrationDate is present (only notes is nullable)")
        void notes_nullable_when_registrationDate_present() {
            Provider p = Provider.create(
                    identification(), commercial(), paymentMethod(),
                    address(), contact(),
                    validRegistrationDate(), null, false);
            assertThat(p.notes()).isNull();
            assertThat(p.registrationDate()).isNotNull();
            assertThat(p.active()).isFalse();
        }

        @Test
        @DisplayName("providerType / isoStatus are first-class members of the aggregate commercial")
        void commercial_exposesProviderTypeAndIsoStatus() {
            Provider p = Provider.create(
                    identification(), commercial(), paymentMethod(),
                    address(), contact(),
                    validRegistrationDate(), null, true);
            assertThat(p.commercial().providerType()).isEqualTo(ProviderType.PROVIDER);
            assertThat(p.commercial().isoStatus()).isEqualTo(IsoStatus.NONE);
        }
    }

    // --- Null rejection ----------------------------------------------------

    @Nested
    @DisplayName("null composite VO rejection")
    class NullVoRejection {

        @Test
        @DisplayName("null identification → InvalidProviderException(identification)")
        void nullIdentification_rejected() {
            assertThatThrownBy(() -> Provider.create(
                    null, commercial(), paymentMethod(),
                    address(), contact(),
                    validRegistrationDate(), null, true))
                    .isInstanceOf(InvalidProviderException.class)
                    .satisfies(ex -> assertThat(((InvalidProviderException) ex).fieldName())
                            .isEqualTo("identification"));
        }

        @Test
        @DisplayName("null commercial → InvalidProviderException(commercial)")
        void nullCommercial_rejected() {
            assertThatThrownBy(() -> Provider.create(
                    identification(), null, paymentMethod(),
                    address(), contact(),
                    validRegistrationDate(), null, true))
                    .isInstanceOf(InvalidProviderException.class)
                    .satisfies(ex -> assertThat(((InvalidProviderException) ex).fieldName())
                            .isEqualTo("commercial"));
        }

        @Test
        @DisplayName("null paymentMethod → InvalidProviderException(paymentMethod)")
        void nullPaymentMethod_rejected() {
            assertThatThrownBy(() -> Provider.create(
                    identification(), commercial(), null,
                    address(), contact(),
                    validRegistrationDate(), null, true))
                    .isInstanceOf(InvalidProviderException.class)
                    .satisfies(ex -> assertThat(((InvalidProviderException) ex).fieldName())
                            .isEqualTo("paymentMethod"));
        }

        @Test
        @DisplayName("null billingAddress is accepted (address is optional at the aggregate level)")
        void nullBillingAddress_accepted() {
            Provider p = Provider.create(
                    identification(), commercial(), paymentMethod(),
                    null, contact(),
                    validRegistrationDate(), null, true);
            assertThat(p.billingAddress()).isNull();
        }

        @Test
        @DisplayName("null contact is accepted (contact is optional at the aggregate level)")
        void nullContact_accepted() {
            Provider p = Provider.create(
                    identification(), commercial(), paymentMethod(),
                    address(), null,
                    validRegistrationDate(), null, true);
            assertThat(p.contact()).isNull();
        }

        @Test
        @DisplayName("null registrationDate → InvalidProviderException(registrationDate)")
        void nullRegistrationDate_rejected() {
            assertThatThrownBy(() -> Provider.create(
                    identification(), commercial(), paymentMethod(),
                    address(), contact(),
                    null, null, true))
                    .isInstanceOf(InvalidProviderException.class)
                    .satisfies(ex -> assertThat(((InvalidProviderException) ex).fieldName())
                            .isEqualTo("registrationDate"));
        }
    }

    // --- Identity (still by code) ----------------------------------------

    @Nested
    @DisplayName("equality & accessors")
    class EqualityAndAccessors {

        @Test
        @DisplayName("two Providers with the same code (in their identification) are equal")
        void equality_byCode() {
            ProviderIdentification aId = ProviderIdentification.create(
                    Code.create(42), Country.create("ES", "España"), ResidenceType.SPAIN,
                    VatNumber.create(new CountryCode("ES"), "12345678E"),
                    IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                    VatRegime.of("R1"), FinancialExpenseRate.of(new BigDecimal("0")), false,
                    new LegalName("Acme S.A."), new TradeName("Acme"));
            ProviderIdentification bId = ProviderIdentification.create(
                    Code.create(42), Country.create("PT", "Portugal"), ResidenceType.EU,
                    VatNumber.create(new CountryCode("PT"), "123456789"),
                    IdentificationType.NIF_IVA, PersonType.PHYSICAL,
                    VatRegime.of("S1"), FinancialExpenseRate.of(new BigDecimal("10.00")), false,
                    new LegalName("Other S.L."), new TradeName("Other"));
            Provider a = Provider.create(aId, commercial(), paymentMethod(), address(), contact(), validRegistrationDate(), null, true);
            Provider b = Provider.create(bId, commercial(), paymentMethod(), address(), contact(), validRegistrationDate(), null, true);
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }

        @Test
        @DisplayName("two Providers with different codes are not equal")
        void inequality_byDifferentCode() {
            ProviderIdentification idA = ProviderIdentification.create(
                    Code.create(1), Country.create("ES", "España"), ResidenceType.SPAIN,
                    VatNumber.create(new CountryCode("ES"), "12345678E"),
                    IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                    null, null, false,
                    new LegalName("Acme S.A."), new TradeName("Acme"));
            ProviderIdentification idB = ProviderIdentification.create(
                    Code.create(2), Country.create("ES", "España"), ResidenceType.SPAIN,
                    VatNumber.create(new CountryCode("ES"), "12345678E"),
                    IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                    null, null, false,
                    new LegalName("Acme S.A."), new TradeName("Acme"));
            Provider a = Provider.create(idA, commercial(), paymentMethod(), address(), contact(), validRegistrationDate(), null, true);
            Provider b = Provider.create(idB, commercial(), paymentMethod(), address(), contact(), validRegistrationDate(), null, true);
            assertThat(a).isNotEqualTo(b);
        }

        @Test
        @DisplayName("Provider is not equal to null or other types")
        void inequality_otherTypes() {
            Provider p = Provider.create(identification(), commercial(), paymentMethod(),
                    address(), contact(), validRegistrationDate(), null, true);
            assertThat(p).isNotEqualTo(null);
            assertThat(p).isNotEqualTo("Provider");
        }

        @Test
        @DisplayName("toString() returns a Provider{key=values, ...} string with all fields")
        void toString_containsAllFields() {
            Provider p = Provider.create(identification(), commercial(), paymentMethod(),
                    address(), contact(), validRegistrationDate(), "VIP supplier", true);
            String s = p.toString();
            assertThat(s).startsWith("Provider{");
            assertThat(s).endsWith("}");
            assertThat(s).contains("code=1");
            assertThat(s).contains("legalName=Acme Proveedor S.L.");
            assertThat(s).contains("tradeName=Acme");
            assertThat(s).contains("vatNumber=12345678E");
            assertThat(s).contains("providerType=PROVIDER");
            assertThat(s).contains("isoStatus=NONE");
            assertThat(s).contains("paymentMethod=Recibo 30 días");
            assertThat(s).contains("active=true");
        }
    }

    @Nested
    @DisplayName("bypass construction (new Provider(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new Provider accepts null required sub-VOs verbatim (Entity → Domain bypass)")
        void acceptsNullRequiredSubVOs() {
            Provider p = new Provider(null, null, null, null, null, null, null, true);
            assertThat(p.identification()).isNull();
            assertThat(p.commercial()).isNull();
            assertThat(p.paymentMethod()).isNull();
            assertThat(p.billingAddress()).isNull();
            assertThat(p.contact()).isNull();
            assertThat(p.registrationDate()).isNull();
            assertThat(p.notes()).isNull();
            assertThat(p.active()).isTrue();
        }

        @Test
        @DisplayName("new Provider preserves verbatim — equality still by identification.code()")
        void preservesVerbatimAndEquality() {
            ProviderIdentification id = ProviderIdentification.create(
                    Code.create(7), Country.create("ES", "España"), ResidenceType.SPAIN,
                    VatNumber.create(new CountryCode("ES"), "12345678E"),
                    IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                    null, null, false,
                    new LegalName("X"), new TradeName("X"));
            Provider a = new Provider(id, null, null, null, null, null, null, true);
            Provider b = new Provider(id, null, null, null, null, null, null, false);
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }
    }
}
