package com.digalco.erp.customer.application.usecase;

import com.digalco.erp.customer.application.dto.CustomerAddressDto;
import com.digalco.erp.customer.application.dto.CustomerCommercialDto;
import com.digalco.erp.customer.application.dto.CustomerContactDto;
import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.dto.CustomerIdentificationDto;
import com.digalco.erp.customer.application.dto.CustomerPaymentMethodDto;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.customer.domain.valueobjects.CreditRisk;
import com.digalco.erp.customer.domain.valueobjects.CustomerAddress;
import com.digalco.erp.customer.domain.valueobjects.CustomerCommercial;
import com.digalco.erp.customer.domain.valueobjects.CustomerContact;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.CustomerPaymentMethod;
import com.digalco.erp.customer.domain.valueobjects.CustomerTypeName;
import com.digalco.erp.customer.domain.valueobjects.RegistrationDate;
import com.digalco.erp.customer.domain.valueobjects.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.Code;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.CountryCode;
import com.digalco.erp.shared.domain.valueobjects.DateTime;
import com.digalco.erp.shared.domain.valueobjects.LegalName;
import com.digalco.erp.shared.domain.valueobjects.PhoneNumber;
import com.digalco.erp.shared.domain.valueobjects.Province;
import com.digalco.erp.shared.domain.valueobjects.TradeName;
import com.digalco.erp.shared.domain.valueobjects.VatNumber;
import com.digalco.erp.shared.domain.valueobjects.WithholdingRate;

/**
 * Pure static mapper between {@link CustomerDto} (HTTP-layer DTO) and
 * {@link Customer} (domain aggregate). Side-effect-free, Spring-free.
 * <p>
 * Two directions:
 * <ul>
 *   <li>{@link #toDomain(CustomerDto)} — DTO → domain. Performs the
 *       bridge-policy translations (replicating {@code tradeName} from
 *       {@code legalName} when null, building the composite
 *       {@link Country} from the wire {@code countryCode} + {@code name}).
 *       Does NOT validate: every VO factory enforces its own invariants
 *       and throws {@code DomainException} on failure, which bubbles up
 *       to the use case for {@code Result.error(...)} translation.</li>
 *   <li>{@link #toDto(Customer)} — domain → DTO. Inverse projection:
 *       unwraps the inner VOs to their primitive form. Used after the
 *       repository returns a domain {@code Customer} so the controller
 *       has a serializable DTO to hand to Spring.</li>
 * </ul>
 * Round-trip is NOT bit-identical: the forward direction normalises
 * inputs (upper-casing country codes, replicating {@code tradeName}),
 * so {@code toDomain(d)} followed by {@code toDto(...)} is idempotent
 * and produces a stable representation of {@code d}.
 */
public final class CustomerMapper {

    private CustomerMapper() {
    }

    /**
     * Translate a {@link CustomerDto} to a {@link Customer}.
     *
     * @param dto the source DTO (must be non-null and structurally valid —
     *            inner VOs are validated by their own factories)
     * @return a fully-built {@code Customer} carrying every attribute
     * @throws com.digalco.erp.shared.domain.exception.DomainException
     *         if any inner VO rejects its inputs
     */
    public static Customer toDomain(CustomerDto dto) {
        // --- Identification -----------------------------------------------
        var idDto = dto.identification();
        Country fiscalCountry = Country.create(idDto.country().countryCode(), idDto.country().name());
        VatNumber vat = VatNumber.create(fiscalCountry.code(), idDto.vatNumber());
        LegalName legalName = LegalName.create(idDto.legalName());
        // tradeName replication: fall back to legalName when null.
        TradeName tradeName = idDto.tradeName() == null
                ? TradeName.create(idDto.legalName())
                : TradeName.create(idDto.tradeName());

        CustomerIdentification identification = CustomerIdentification.create(
                Code.create(idDto.code()),
                fiscalCountry,
                idDto.residenceType(),
                vat,
                idDto.identificationType(),
                idDto.personType(),
                VatRegime.of(idDto.vatRegime()),
                WithholdingRate.of(idDto.withholdings()),
                idDto.taxInvestment(),
                legalName,
                tradeName,
                idDto.activity() == null ? null : com.digalco.erp.customer.domain.valueobjects.Activity.of(idDto.activity()),
                com.digalco.erp.customer.domain.valueobjects.GroupCode.of(idDto.groupCode()));

        // --- Commercial (no paymentMethod / no paymentDays anymore) -------
        var cDto = dto.commercial();
        // Currency is non-null on the wire: Jackson rejects unknown wire
        // values before the mapper runs (400 path). When Datom omits the
        // field the DTO carries null and we default to EUR — the
        // bridge's base currency per the Wingest convention.
        com.digalco.erp.customer.domain.valueobjects.Currency currency =
                cDto.currency() == null
                        ? com.digalco.erp.customer.domain.valueobjects.Currency.EUR
                        : cDto.currency();
        CustomerCommercial commercial = CustomerCommercial.create(
                cDto.billingType(),
                CreditRisk.of(cDto.creditRisk()),
                CustomerTypeName.create(cDto.customerType()),
                com.digalco.erp.shared.domain.valueobjects.AgentName.create(cDto.agent()),
                cDto.transportType(),
                com.digalco.erp.shared.domain.valueobjects.ShippingServiceName.create(cDto.shippingService()),
                currency);

        // --- PaymentMethod (extracted component) ---------------------------
        var pmDto = dto.paymentMethod();
        CustomerPaymentMethod paymentMethod = CustomerPaymentMethod.create(
                com.digalco.erp.shared.domain.valueobjects.PaymentMethodName.create(pmDto.paymentMethod()),
                com.digalco.erp.shared.domain.valueobjects.PaymentDays.of(pmDto.paymentDays()),
                pmDto.intervalDays() == null
                        ? null
                        : com.digalco.erp.shared.domain.valueobjects.PaymentIntervalDays.create(pmDto.intervalDays()),
                pmDto.numberOfPayments() == null
                        ? null
                        : com.digalco.erp.shared.domain.valueobjects.NumberOfPayments.create(pmDto.numberOfPayments()));

        // --- Address ------------------------------------------------------
        // billingAddress is optional at the aggregate level: a customer may
        // be carried without a postal address. When present, CustomerAddress.create
        // enforces the mandatory-sub-VO invariants (streetName, city,
        // postalCode, addressCountryCode, addressCountryName).
        var aDto = dto.billingAddress();
        CustomerAddress billingAddress = aDto == null
                ? null
                : CustomerAddress.create(
                        aDto.streetType(),
                        aDto.streetName(),
                        aDto.streetNumber(),
                        aDto.floor(),
                        aDto.apartment(),
                        aDto.city(),
                        aDto.postalCode(),
                        aDto.province(),
                        aDto.country().countryCode(),
                        aDto.country().name());

        // --- Contact ------------------------------------------------------
        // contact is optional at the aggregate level: a customer may be
        // carried without a contact. When present, CustomerContact.create
        // enforces the sub-VO invariants (PhoneNumber pair, Email format,
        // ContactPersonFirstName non-blank, ContactPersonLastName non-null).
        var ctDto = dto.contact();
        CustomerContact contact = ctDto == null
                ? null
                : CustomerContact.create(
                        PhoneNumber.create(ctDto.phonePrefix(), ctDto.phoneNumber()),
                        com.digalco.erp.shared.domain.valueobjects.Email.create(ctDto.email()),
                        com.digalco.erp.shared.domain.valueobjects.ContactPersonFirstName.create(ctDto.contactPersonFirstName()),
                        com.digalco.erp.shared.domain.valueobjects.ContactPersonLastName.create(ctDto.contactPersonLastName()));

        // --- Aggregate -----------------------------------------------------
        return Customer.create(
                identification,
                commercial,
                paymentMethod,
                billingAddress,
                contact,
                RegistrationDate.of(DateTime.of(dto.registrationDate())),
                dto.notes(),
                dto.active());
    }

    /**
     * Inverse of {@link #toDomain(CustomerDto)}: projects a domain
     * {@link Customer} back into its serialisable DTO form. Country
     * composites are emitted via {@code CountryDto.from(country)};
     * {@code phonePrefix} is {@code null} when the domain carries no
     * international prefix (domestic-mode phone). The
     * {@code registrationDate} VO is unwrapped via
     * {@code .dateTime().value()} so Jackson can format it with
     * {@code DateTime.FORMAT}. The remaining scalars ({@code notes},
     * {@code active}) pass through verbatim, including {@code null}.
     *
     * @param customer the domain aggregate (must be non-null)
     * @return a fully-populated {@link CustomerDto}
     */
    public static CustomerDto toDto(Customer customer) {
        return new CustomerDto(
                CustomerIdentificationDto.from(customer.identification()),
                CustomerCommercialDto.from(customer.commercial()),
                CustomerPaymentMethodDto.from(customer.paymentMethod()),
                CustomerAddressDto.from(customer.billingAddress()),
                CustomerContactDto.from(customer.contact()),
                customer.registrationDate() == null
                        ? null
                        : customer.registrationDate().dateTime().value(),
                customer.notes(),
                customer.active()
        );
    }
}