package com.digalco.erp.customer.application.usecase;

import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.customer.domain.valueobjects.CustomerAddress;
import com.digalco.erp.customer.domain.valueobjects.CustomerCommercial;
import com.digalco.erp.customer.domain.valueobjects.CustomerContact;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.shared.domain.valueobjects.WithholdingRate;
import com.digalco.erp.customer.domain.valueobjects.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.Code;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.LegalName;
import com.digalco.erp.shared.domain.valueobjects.TradeName;
import com.digalco.erp.shared.domain.valueobjects.VatNumber;

/**
 * Pure static mapper from {@link CustomerDto} (HTTP-layer DTO) to
 * {@link Customer} (domain aggregate). Side-effect-free, Spring-free.
 * <p>
 * Responsibilities:
 * <ul>
 *   <li>Build the four composite VOs ({@link CustomerIdentification},
 *       {@link CustomerCommercial}, {@link CustomerAddress},
 *       {@link CustomerContact}) from the nested DTOs.</li>
 *   <li>Replicate {@code tradeName} from {@code legalName} when the
 *       former is {@code null}.</li>
 *   <li>Parse the {@code identification.countryCode} and the
 *       {@code addressCountryCode} through the {@link Country} value
 *       object (alpha-2 ISO 3166-1 invariant — see ADR-006 §2).</li>
 * </ul>
 * The mapper performs <strong>no validation</strong>: every VO factory
 * enforces its own invariants and throws the corresponding
 * {@code DomainException} subclass on failure. The mapper does not catch
 * them — they bubble up to the use case for {@code Result.error(...)}
 * translation.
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
                tradeName);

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
                dto.registrationDate(),
                dto.notes());
    }
}