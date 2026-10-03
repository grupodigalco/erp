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

/**
 * Object Mother for the domain {@link Customer} aggregate, used by the
 * Wingest adapter integration tests.
 *
 * <h2>Why a domain-level Mother</h2>
 *
 * The integration tests exercise the {@code WingestCustomerGateway} port
 * implementation. The SUT receives a domain {@code Customer} (not a DTO);
 * the HTTP layer is above this test. The Mother's job is to produce a
 * realistic, validated {@code Customer} that the adapter can map to its
 * JPA entity without the test having to re-derive the full VO graph.
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #build()} — happy-path Customer built exclusively through
 *       VO validated factories. Every default is non-null, non-blank,
 *       and consistent with the {@code "Recibo 30 días"} payment method
 *       seeded in the {@code forpag} table.</li>
 *   <li>{@link #buildWithBlankPaymentMethodName()} / {@link #buildWithNullPostalCode()}
 *       — bypass builders for the two {@code Locate*UseCase} defensive-guard
 *       scenarios. Use the unvalidated canonical constructors of the
 *       affected sub-VOs ({@link PaymentMethodName}, {@link PostalCode})
 *       so the test can deliver an <em>invalid</em> value to the adapter
 *       and observe the error translation without the Mother's own
 *       validation throwing first.</li>
 * </ul>
 *
 * <p>Chainable {@code with*()} setters override the defaults for the
 * happy-path builder only. The bypass builders use fixed invalid values
 * for the targeted field and keep the rest at the defaults — no
 * {@code with*} is needed.</p>
 *
 * <p>Post-ADR-011: the Mother uses {@code Country.create(code, name)}
 * for the fiscal + billing countries and a default Spanish name; the
 * fiscal country is the {@link CountryCode} source for {@link VatNumber}.
 * The phone no longer carries a country — it carries a +prefix only.</p>
 */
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

    /**
     * Derive a {@link ResidenceType} from the fiscal country code. ES → SPAIN,
     * everything else → EU. Covers the cases the IT exercises (PT, IT) plus
     * the default ES path used by every other test in the file.
     */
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

    /**
     * Default registration timestamp applied by every builder — a fixed
     * past instant so the suite stays deterministic. The Mother historically
     * passed {@code null} here, but the domain invariant change in
     * {@code customer-registrationdate-required-and-ts-stamping} made
     * {@code registrationDate} mandatory at {@code Customer.create(...)};
     * a non-null value is required for every builder the Mother exposes.
     */
    private RegistrationDate defaultRegistrationDate() {
        return RegistrationDate.of(
                DateTime.of(LocalDateTime.of(2024, 1, 15, 9, 30)));
    }

    /**
     * Build a fully-validated {@code Customer} using the current default
     * field values (overridden via the {@code with*} setters).
     */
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

    /**
     * Build a Customer whose payment-method name is blank ({@code ""}).
     * <p>
     * Bypasses {@link PaymentMethodName#create(String)} (which throws on
     * blank) by using the unvalidated canonical constructor. The adapter
     * forwards this name to {@code LocatePaymentMethodUseCase.locate},
     * whose own defensive guard (REQ-PML-10) short-circuits to
     * {@code PaymentMethodError.Validation} — the adapter then maps it
     * to {@code ErrorSincronizacion.ValidationError}.
     */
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

    /**
     * Build a Customer whose billing-address postal code is {@code null}.
     * <p>
     * Bypasses {@link PostalCode#create(String)} (which throws on null)
     * by using the unvalidated canonical constructor on {@code PostalCode}
     * and the canonical constructor of {@link CustomerAddress} (which
     * accepts already-built sub-VOs without re-validating them). The
     * adapter forwards the null value to
     * {@code LocatePostalCodeUseCase.locate}, whose defensive guard
     * short-circuits to {@code PostalCodeError.Validation} — the adapter
     * then maps it to {@code ErrorSincronizacion.ValidationError}.
     */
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