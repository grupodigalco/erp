package com.digalco.erp.provider.infrastructure.erp.wingest.testutil;

import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.provider.domain.valueobjects.IsoStatus;
import com.digalco.erp.provider.domain.valueobjects.ProviderCommercial;
import com.digalco.erp.provider.domain.valueobjects.ProviderIdentification;
import com.digalco.erp.provider.domain.valueobjects.ProviderType;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.shared.domain.valueobjects.payment.Currency;
import com.digalco.erp.shared.domain.valueobjects.payment.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;
import com.digalco.erp.shared.domain.valueobjects.contact.Contact;
import com.digalco.erp.shared.domain.valueobjects.contact.Email;
import com.digalco.erp.shared.domain.valueobjects.contact.PhoneNumber;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.domain.valueobjects.temporal.DateTime;
import com.digalco.erp.shared.domain.valueobjects.temporal.RegistrationDate;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.identity.VatNumber;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonLastName;
import com.digalco.erp.shared.domain.valueobjects.name.LegalName;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.domain.valueobjects.tax.FinancialExpenseRate;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class ProviderMother {

    private int code = 1234567;
    private String legalName = "EMPRESA TEST S.L.";
    private String tradeName = "EMPRESA TEST";
    private String vatNumber = "B12345678";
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
    private boolean active = true;
    private String notes = null;
    private String email = "user@example.com";
    private RegistrationDate registrationDate = null;
    private Currency currency = Currency.EUR;
    private String contactLastName = "Pérez";
    private VatRegime vatRegime = VatRegime.of("R1");
    private IdentificationType identificationType = IdentificationType.NIF_CIF_NIE;
    private FinancialExpenseRate financialExpenseRate = FinancialExpenseRate.of(new BigDecimal("3.50"));
    private ProviderType providerType = ProviderType.PROVIDER;
    private IsoStatus isoStatus = IsoStatus.NONE;
    private String shippingService = "Portes Pagados";
    private String city = "A Coruña";

    private ProviderMother() {
    }

    public static ProviderMother aValidProvider() {
        return new ProviderMother();
    }

    public ProviderMother withCode(int code) {
        this.code = code;
        return this;
    }

    public ProviderMother withLegalName(String legalName) {
        this.legalName = legalName;
        return this;
    }

    public ProviderMother withVatNumber(String vatNumber) {
        this.vatNumber = vatNumber;
        return this;
    }

    public ProviderMother withFiscalCountryCode(String fiscalCountryCode) {
        this.fiscalCountryCode = fiscalCountryCode;
        return this;
    }

    public ProviderMother withPaymentMethodName(String paymentMethodName) {
        this.paymentMethodName = paymentMethodName;
        return this;
    }

    public ProviderMother withPaymentDays(List<Integer> paymentDays) {
        this.paymentDays = paymentDays;
        return this;
    }

    public ProviderMother withIntervalDays(Integer intervalDays) {
        this.intervalDays = intervalDays;
        return this;
    }

    public ProviderMother withNumberOfPayments(Integer numberOfPayments) {
        this.numberOfPayments = numberOfPayments;
        return this;
    }

    public ProviderMother withPostalCode(String postalCode) {
        this.postalCode = postalCode;
        return this;
    }

    public ProviderMother withBillingCountryCode(String billingCountryCode) {
        this.billingCountryCode = billingCountryCode;
        return this;
    }

    public ProviderMother withPhonePrefix(String phonePrefix) {
        this.phonePrefix = phonePrefix;
        return this;
    }

    public ProviderMother withoutBillingAddress() {
        this.hasBillingAddress = false;
        return this;
    }

    public ProviderMother withoutContact() {
        this.hasContact = false;
        return this;
    }

    public ProviderMother withActive(boolean active) {
        this.active = active;
        return this;
    }

    public ProviderMother withNotes(String notes) {
        this.notes = notes;
        return this;
    }

    public ProviderMother withEmail(String email) {
        this.email = email;
        return this;
    }

    public ProviderMother withTradeName(String tradeName) {
        this.tradeName = tradeName;
        return this;
    }

    public ProviderMother withRegistrationDate(LocalDateTime value) {
        this.registrationDate = value == null
                ? null
                : RegistrationDate.of(DateTime.of(value));
        return this;
    }

    public ProviderMother withCurrency(Currency currency) {
        this.currency = currency;
        return this;
    }

    public ProviderMother withContactLastName(String contactLastName) {
        this.contactLastName = contactLastName;
        return this;
    }

    public ProviderMother withResidenceType(ResidenceType residenceType) {
        this.residenceType = residenceType;
        return this;
    }

    private ResidenceType residenceType = ResidenceType.SPAIN;

    public ProviderMother withVatRegime(VatRegime vatRegime) {
        this.vatRegime = vatRegime;
        return this;
    }

    public ProviderMother withIdentificationType(IdentificationType identificationType) {
        this.identificationType = identificationType;
        return this;
    }

    public ProviderMother withFinancialExpenseRate(FinancialExpenseRate financialExpenseRate) {
        this.financialExpenseRate = financialExpenseRate;
        return this;
    }

    public ProviderMother withProviderType(ProviderType providerType) {
        this.providerType = providerType;
        return this;
    }

    public ProviderMother withIsoStatus(IsoStatus isoStatus) {
        this.isoStatus = isoStatus;
        return this;
    }

    public ProviderMother withShippingService(String shippingService) {
        this.shippingService = shippingService;
        return this;
    }

    public ProviderMother withCity(String city) {
        this.city = city;
        return this;
    }

    private RegistrationDate defaultRegistrationDate() {
        return registrationDate != null
                ? registrationDate
                : RegistrationDate.of(DateTime.of(LocalDateTime.of(2024, 1, 15, 9, 30)));
    }

    public Provider build() {
        PaymentMethod paymentMethod = PaymentMethod.create(
                PaymentMethodName.create(paymentMethodName),
                PaymentDays.of(paymentDays),
                intervalDays == null ? null : PaymentIntervalDays.create(intervalDays),
                numberOfPayments == null ? null : NumberOfPayments.create(numberOfPayments));

        Address billingAddress = hasBillingAddress ? buildBillingAddress() : null;
        Contact contact = hasContact ? buildContact() : null;

        return Provider.create(
                buildIdentification(),
                buildCommercial(),
                paymentMethod,
                billingAddress,
                contact,
                defaultRegistrationDate(),
                notes,
                active);
    }

    private ProviderIdentification buildIdentification() {
        Country fiscalCountry = Country.create(fiscalCountryCode, fiscalCountryName);
        return ProviderIdentification.create(
                Code.create(code),
                fiscalCountry,
                residenceType,
                VatNumber.create(fiscalCountry.code(), vatNumber),
                identificationType,
                PersonType.LEGAL,
                vatRegime,
                financialExpenseRate,
                false,
                LegalName.create(legalName),
                TradeName.create(tradeName));
    }

    private ProviderCommercial buildCommercial() {
        return new ProviderCommercial(
                providerType,
                isoStatus,
                new AgentName(""),
                TransportType.PAID,
                ShippingServiceName.create(shippingService),
                currency);
    }

    private Address buildBillingAddress() {
        return Address.create(
                "CL", "Calle Real", "6", null, null,
                city, postalCode, city, billingCountryCode, billingCountryName);
    }

    private Contact buildContact() {
        return Contact.create(
                PhoneNumber.create(phonePrefix, "981123456"),
                Email.create(email),
                ContactPersonFirstName.create("Juan"),
                ContactPersonLastName.create(contactLastName));
    }
}
