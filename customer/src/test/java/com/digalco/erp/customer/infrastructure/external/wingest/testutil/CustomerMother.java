package com.digalco.erp.customer.infrastructure.external.wingest.testutil;

import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.customer.domain.valueobjects.CustomerAddress;
import com.digalco.erp.customer.domain.valueobjects.CustomerCommercial;
import com.digalco.erp.customer.domain.valueobjects.CustomerContact;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.CustomerPaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.AgentName;
import com.digalco.erp.shared.domain.valueobjects.BillingType;
import com.digalco.erp.customer.domain.valueobjects.CreditRisk;
import com.digalco.erp.shared.domain.valueobjects.City;
import com.digalco.erp.shared.domain.valueobjects.Code;
import com.digalco.erp.shared.domain.valueobjects.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.ContactPersonLastName;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.CountryCode;
import com.digalco.erp.shared.domain.valueobjects.DateTime;
import com.digalco.erp.shared.domain.valueobjects.Email;
import com.digalco.erp.shared.domain.valueobjects.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.LegalName;
import com.digalco.erp.shared.domain.valueobjects.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.PaymentMethodName;
import com.digalco.erp.shared.domain.valueobjects.PersonType;
import com.digalco.erp.shared.domain.valueobjects.PhoneNumber;
import com.digalco.erp.shared.domain.valueobjects.PostalCode;
import com.digalco.erp.shared.domain.valueobjects.Province;
import com.digalco.erp.shared.domain.valueobjects.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.StreetName;
import com.digalco.erp.shared.domain.valueobjects.StreetNumber;
import com.digalco.erp.shared.domain.valueobjects.StreetType;
import com.digalco.erp.shared.domain.valueobjects.TradeName;
import com.digalco.erp.shared.domain.valueobjects.TransportType;
import com.digalco.erp.shared.domain.valueobjects.VatNumber;
import com.digalco.erp.shared.domain.valueobjects.WithholdingRate;
import com.digalco.erp.customer.domain.valueobjects.Activity;
import com.digalco.erp.customer.domain.valueobjects.CustomerTypeName;
import com.digalco.erp.customer.domain.valueobjects.Currency;
import com.digalco.erp.customer.domain.valueobjects.RegistrationDate;
import com.digalco.erp.customer.domain.valueobjects.VatRegime;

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
                intervalDays == null ? null : com.digalco.erp.shared.domain.valueobjects.PaymentIntervalDays.create(intervalDays),
                numberOfPayments == null ? null : com.digalco.erp.shared.domain.valueobjects.NumberOfPayments.create(numberOfPayments));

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