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
import com.digalco.erp.shared.domain.valueobjects.Email;
import com.digalco.erp.shared.domain.valueobjects.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.LegalName;
import com.digalco.erp.shared.domain.valueobjects.PaymentDay;
import com.digalco.erp.shared.domain.valueobjects.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.PaymentMethodName;
import com.digalco.erp.shared.domain.valueobjects.PersonType;
import com.digalco.erp.shared.domain.valueobjects.PhoneNumber;
import com.digalco.erp.shared.domain.valueobjects.PostalCode;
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
import com.digalco.erp.customer.domain.valueobjects.CreditRisk;
import com.digalco.erp.customer.domain.valueobjects.VatRegime;

import java.math.BigDecimal;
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
 * {@code with*} is needed.
 *
 * <p>This class is test-only and lives under {@code src/test/java};
 * production code never imports it.
 */
public final class CustomerMother {

    private int code = 1234567;
    private String legalName = "ACME S.L.";
    private String tradeName = "ACME";
    private String vatNumber = "12345678E";
    private String paymentMethodName = "Recibo 30 días";
    private List<Integer> paymentDays = List.of(15, 30);
    private String postalCode = "15010";
    private String billingCountryCode = "ES";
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

    public CustomerMother withPaymentMethodName(String paymentMethodName) {
        this.paymentMethodName = paymentMethodName;
        return this;
    }

    public CustomerMother withPaymentDays(List<Integer> paymentDays) {
        this.paymentDays = paymentDays;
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

    public CustomerMother withoutBillingAddress() {
        this.hasBillingAddress = false;
        return this;
    }

    public CustomerMother withoutContact() {
        this.hasContact = false;
        return this;
    }

    /**
     * Build a fully-validated {@code Customer} using the current default
     * field values (overridden via the {@code with*} setters).
     */
    public Customer build() {
        CustomerPaymentMethod paymentMethod = CustomerPaymentMethod.create(
                PaymentMethodName.create(paymentMethodName),
                PaymentDays.of(paymentDays));

        CustomerAddress billingAddress = hasBillingAddress ? buildBillingAddress() : null;
        CustomerContact contact = hasContact ? buildContact() : null;

        return Customer.create(
                buildIdentification(),
                buildCommercial(),
                paymentMethod,
                billingAddress,
                contact,
                null,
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
                PaymentDays.of(paymentDays));

        return Customer.create(
                buildIdentification(),
                buildCommercial(),
                paymentMethod,
                null,
                null,
                null,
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
                PaymentDays.of(paymentDays));

        CustomerAddress billingAddress = new CustomerAddress(
                new StreetType("CL"),
                new StreetName("Calle Real"),
                new StreetNumber("6"),
                null,
                null,
                new City("A Coruña"),
                new PostalCode(null),
                new Country(billingCountryCode));

        return Customer.create(
                buildIdentification(),
                buildCommercial(),
                paymentMethod,
                billingAddress,
                null,
                null,
                null,
                true);
    }

    // --- Internal builders ------------------------------------------------

    private CustomerIdentification buildIdentification() {
        Country fiscalCountry = Country.create("ES");
        return CustomerIdentification.create(
                Code.create(code),
                fiscalCountry,
                ResidenceType.SPAIN,
                VatNumber.create(fiscalCountry, vatNumber),
                IdentificationType.NIF_CIF_NIE,
                PersonType.LEGAL,
                VatRegime.of("R1"),
                WithholdingRate.of(new BigDecimal("15.00")),
                false,
                LegalName.create(legalName),
                TradeName.create(tradeName),
                Activity.of(List.of("Empresa")));
    }

    private CustomerCommercial buildCommercial() {
        return CustomerCommercial.create(
                BillingType.MONTHLY,
                CreditRisk.of(new BigDecimal("1500.00")),
                CustomerTypeName.create("Cliente Final"),
                AgentName.create("Zoca"),
                TransportType.PAID,
                ShippingServiceName.create("Servicio Normal"));
    }

    private CustomerAddress buildBillingAddress() {
        return CustomerAddress.create(
                "CL", "Calle Real", "6", null, null,
                "A Coruña", postalCode, billingCountryCode);
    }

    private CustomerContact buildContact() {
        Country phoneCountry = Country.create("ES");
        return CustomerContact.create(
                PhoneNumber.create(phoneCountry, "+34", "981123456"),
                Email.create("user@example.com"),
                ContactPersonFirstName.create("Juan"),
                ContactPersonLastName.create("Pérez"));
    }
}
