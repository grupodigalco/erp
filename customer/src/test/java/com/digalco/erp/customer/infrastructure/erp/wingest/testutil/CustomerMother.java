package com.digalco.erp.customer.infrastructure.erp.wingest.testutil;

import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.customer.domain.valueobjects.CustomerAddress;
import com.digalco.erp.customer.domain.valueobjects.CustomerCommercial;
import com.digalco.erp.customer.domain.valueobjects.CustomerContact;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.CustomerPaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.customer.domain.valueobjects.CreditRisk;
import com.digalco.erp.shared.domain.valueobjects.address.City;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonLastName;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.domain.valueobjects.temporal.DateTime;
import com.digalco.erp.shared.domain.valueobjects.contact.Email;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.name.LegalName;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.contact.PhoneNumber;
import com.digalco.erp.shared.domain.valueobjects.address.PostalCode;
import com.digalco.erp.shared.domain.valueobjects.address.Province;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.address.StreetName;
import com.digalco.erp.shared.domain.valueobjects.address.StreetNumber;
import com.digalco.erp.shared.domain.valueobjects.address.StreetType;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.domain.valueobjects.identity.VatNumber;
import com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate;
import com.digalco.erp.customer.domain.valueobjects.Activity;
import com.digalco.erp.customer.domain.valueobjects.CustomerTypeName;
import com.digalco.erp.customer.domain.valueobjects.Currency;
import com.digalco.erp.shared.domain.valueobjects.temporal.RegistrationDate;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class CustomerMother {

    private int code = 1234567;
    private String legalName = "ACME S.L.";
    private String tradeName = "ACME";
    private String vatNumber = "12345678E";
    private String fiscalCountryCode = "ES";
    private String fiscalCountryName = "España";
    private String paymentMethodName = "Recibo 30 días";
    private List<Integer> paymentDays = List.of(15, 30);
    private Integer intervalDays = null;
    private Integer numberOfPayments = null;
    private String postalCode = "15010";
    private String billingCountryCode = "ES";
    private String billingCountryName = "España";
    private String phonePrefix = "+34";
    private boolean hasBillingAddress = true;
    private boolean hasContact = true;

    private CustomerMother() {
    }

    public static CustomerMother aValidCustomer() {
        return new CustomerMother();
    }

    public CustomerMother withCode(int code) {
        this.code = code;
        return this;
    }

    public CustomerMother withLegalName(String legalName) {
        this.legalName = legalName;
        return this;
    }

    public CustomerMother withVatNumber(String vatNumber) {
        this.vatNumber = vatNumber;
        return this;
    }

    public CustomerMother withFiscalCountryCode(String fiscalCountryCode) {
        this.fiscalCountryCode = fiscalCountryCode;
        return this;
    }

    
    private static ResidenceType residenceFor(String fiscalCountryCode) {
        return "ES".equals(fiscalCountryCode) ? ResidenceType.SPAIN : ResidenceType.EU;
    }

    public CustomerMother withPaymentMethodName(String paymentMethodName) {
        this.paymentMethodName = paymentMethodName;
        return this;
    }

    public CustomerMother withPaymentDays(List<Integer> paymentDays) {
        this.paymentDays = paymentDays;
        return this;
    }

    public CustomerMother withIntervalDays(Integer intervalDays) {
        this.intervalDays = intervalDays;
        return this;
    }

    public CustomerMother withNumberOfPayments(Integer numberOfPayments) {
        this.numberOfPayments = numberOfPayments;
        return this;
    }

    public CustomerMother withPostalCode(String postalCode) {
        this.postalCode = postalCode;
        return this;
    }

    public CustomerMother withBillingCountryCode(String billingCountryCode) {
        this.billingCountryCode = billingCountryCode;
        return this;
    }

    public CustomerMother withPhonePrefix(String phonePrefix) {
        this.phonePrefix = phonePrefix;
        return this;
    }

    public CustomerMother withoutBillingAddress() {
        this.hasBillingAddress = false;
        return this;
    }

    public CustomerMother withoutContact() {
        this.hasContact = false;
        return this;
    }

    
    private RegistrationDate defaultRegistrationDate() {
        return RegistrationDate.of(
                DateTime.of(LocalDateTime.of(2024, 1, 15, 9, 30)));
    }

    
    public Customer build() {
        CustomerPaymentMethod paymentMethod = CustomerPaymentMethod.create(
                PaymentMethodName.create(paymentMethodName),
                PaymentDays.of(paymentDays),
                intervalDays == null ? null : com.digalco.erp.shared.domain.valueobjects.payment.PaymentIntervalDays.create(intervalDays),
                numberOfPayments == null ? null : com.digalco.erp.shared.domain.valueobjects.payment.NumberOfPayments.create(numberOfPayments));

        CustomerAddress billingAddress = hasBillingAddress ? buildBillingAddress() : null;
        CustomerContact contact = hasContact ? buildContact() : null;

        return Customer.create(
                buildIdentification(),
                buildCommercial(),
                paymentMethod,
                billingAddress,
                contact,
                defaultRegistrationDate(),
                null,
                true);
    }

    
    public Customer buildWithBlankPaymentMethodName() {
        CustomerPaymentMethod paymentMethod = new CustomerPaymentMethod(
                new PaymentMethodName(""),
                PaymentDays.of(paymentDays),
                null,
                null);

        return Customer.create(
                buildIdentification(),
                buildCommercial(),
                paymentMethod,
                null,
                null,
                defaultRegistrationDate(),
                null,
                true);
    }

    
    public Customer buildWithNullPostalCode() {
        CustomerPaymentMethod paymentMethod = CustomerPaymentMethod.create(
                PaymentMethodName.create(paymentMethodName),
                PaymentDays.of(paymentDays),
                null,
                null);

        CustomerAddress billingAddress = new CustomerAddress(
                new StreetType("CL"),
                new StreetName("Calle Real"),
                new StreetNumber("6"),
                null,
                null,
                new City("A Coruña"),
                new PostalCode(null),
                new Province("A Coruña"),
                new Country(new CountryCode(billingCountryCode), null));

        return Customer.create(
                buildIdentification(),
                buildCommercial(),
                paymentMethod,
                billingAddress,
                null,
                defaultRegistrationDate(),
                null,
                true);
    }

    // --- Internal builders ------------------------------------------------

    private CustomerIdentification buildIdentification() {
        Country fiscalCountry = Country.create(fiscalCountryCode, fiscalCountryName);
        return CustomerIdentification.create(
                Code.create(code),
                fiscalCountry,
                residenceFor(fiscalCountryCode),
                VatNumber.create(fiscalCountry.code(), vatNumber),
                IdentificationType.NIF_CIF_NIE,
                PersonType.LEGAL,
                VatRegime.of("R1"),
                WithholdingRate.of(new BigDecimal("15.00")),
                false,
                LegalName.create(legalName),
                TradeName.create(tradeName),
                Activity.of(List.of("Empresa")),
                null);
    }

    private CustomerCommercial buildCommercial() {
        return CustomerCommercial.create(
                BillingType.MONTHLY,
                CreditRisk.of(new BigDecimal("1500.00")),
                CustomerTypeName.create("Cliente Final"),
                AgentName.create("Zoca"),
                TransportType.PAID,
                ShippingServiceName.create("Servicio Normal"),
                Currency.EUR);
    }

    private CustomerAddress buildBillingAddress() {
        return CustomerAddress.create(
                "CL", "Calle Real", "6", null, null,
                "A Coruña", postalCode, "A Coruña", billingCountryCode, billingCountryName);
    }

    private CustomerContact buildContact() {
        return CustomerContact.create(
                PhoneNumber.create(phonePrefix, "981123456"),
                Email.create("user@example.com"),
                ContactPersonFirstName.create("Juan"),
                ContactPersonLastName.create("Pérez"));
    }
}