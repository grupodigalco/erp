package com.digalco.erp.customer.application.usecase;

import com.digalco.erp.customer.application.dto.CustomerAddressDto;
import com.digalco.erp.customer.application.dto.CustomerCommercialDto;
import com.digalco.erp.customer.application.dto.CustomerContactDto;
import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.dto.CustomerIdentificationDto;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.customer.domain.valueobjects.CustomerAddress;
import com.digalco.erp.customer.domain.valueobjects.CustomerCommercial;
import com.digalco.erp.customer.domain.valueobjects.CustomerContact;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.RegistrationDate;
import com.digalco.erp.customer.domain.valueobjects.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.Code;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.DateTime;
import com.digalco.erp.shared.domain.valueobjects.WithholdingRate;
import com.digalco.erp.shared.domain.valueobjects.LegalName;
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
 *       {@code legalName} when null, upper-casing the country codes).
 *       Does NOT validate: every VO factory enforces its own invariants
 *       and throws {@code DomainException} on failure, which bubbles up
 *       to the use case for {@code Result.error(...)} translation.</li>
 *   <li>{@link #toDto(Customer)} — domain → DTO. Inverse projection:
 *       unwraps the inner VOs to their primitive form and emits ISO
 *       country codes upper-cased. Used after the repository returns a
 *       domain {@code Customer} so the controller has a serializable
 *       DTO to hand to Spring.</li>
 * </ul>
 * Round-trip is NOT bit-identical: the forward direction normalises
 * inputs (upper-casing, {@code tradeName} replication), so
 * {@code toDomain(d)} followed by {@code toDto(...)} is idempotent and
 * produces a stable representation of {@code d}.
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
        Country fiscalCountry = new Country(idDto.countryCode());
        VatNumber vat = VatNumber.create(fiscalCountry, idDto.vatNumber());
        LegalName legalName = new LegalName(idDto.legalName());
        // tradeName replication: fall back to legalName when null.
        TradeName tradeName = idDto.tradeName() == null
                ? new TradeName(idDto.legalName())
                : new TradeName(idDto.tradeName());

        CustomerIdentification identification = CustomerIdentification.create(
                Code.create(idDto.code()),
                fiscalCountry,
                idDto.residenceType(),
                vat,
                idDto.identificationType(),
                idDto.personType(),
                VatRegime.of(idDto.vatRegime()),
                WithholdingRate.of(idDto.withholdings()),
                legalName,
                tradeName,
                idDto.activity() == null ? null : new com.digalco.erp.customer.domain.valueobjects.Activity(idDto.activity()));

        // --- Commercial ---------------------------------------------------
        var cDto = dto.commercial();
        CustomerCommercial commercial = CustomerCommercial.create(
                cDto.billingType(),
                cDto.paymentMethod(),
                cDto.paymentDays(),
                cDto.creditRisk(),
                cDto.customerType(),
                cDto.agent(),
                cDto.transportType(),
                cDto.shippingService());

        // --- Address ------------------------------------------------------
        var aDto = dto.billingAddress();
        CustomerAddress billingAddress = CustomerAddress.create(
                aDto.streetType(),
                aDto.streetName(),
                aDto.streetNumber(),
                aDto.floor(),
                aDto.apartment(),
                aDto.city(),
                aDto.postalCode(),
                aDto.addressCountryCode());

        // --- Contact ------------------------------------------------------
        var ctDto = dto.contact();
        CustomerContact contact = new CustomerContact(
                ctDto.phone(),
                ctDto.email(),
                ctDto.contactPersonFirstName(),
                ctDto.contactPersonLastName());

        // --- Aggregate -----------------------------------------------------
        return Customer.create(
                identification,
                commercial,
                billingAddress,
                contact,
                RegistrationDate.of(DateTime.of(dto.registrationDate())),
                dto.notes(),
                dto.active());
    }

    /**
     * Inverse of {@link #toDomain(CustomerDto)}: projects a domain
     * {@link Customer} back into its serialisable DTO form. Country
     * codes are emitted upper-cased via {@link Enum#name()}; the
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
