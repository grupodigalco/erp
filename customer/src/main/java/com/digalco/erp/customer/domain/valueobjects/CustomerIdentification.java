package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.valueobjects.Code;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.LegalName;
import com.digalco.erp.shared.domain.valueobjects.PersonType;
import com.digalco.erp.shared.domain.valueobjects.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.TradeName;
import com.digalco.erp.shared.domain.valueobjects.VatNumber;
import com.digalco.erp.shared.domain.valueobjects.WithholdingRate;

/**
 * Composite value object that groups every attribute that defines the
 * customer's identity in the domain: external code, fiscal country,
 * residence, VAT number, identification type, person type, tax regime,
 * withholdings, tax-investment flag, legal name, trade name, activity
 * and group membership code.
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(Code, Country, ResidenceType, VatNumber,
 *       IdentificationType, PersonType, VatRegime, WithholdingRate, boolean,
 *       LegalName, TradeName, Activity, GroupCode)} — validated, for DTO →
 *       Domain. Inner VOs MUST be already validated by their own factories.
 *       Aggregate-level {@code require()} rejects {@code null} on any
 *       of the nine required components (everything except
 *       {@code vatRegime}, {@code withholdings} and {@code groupCode},
 *       which are optional).</li>
 *   <li>{@code new CustomerIdentification(...)} — unvalidated, for
 *       Entity → Domain. The canonical constructor accepts any
 *       combination of components including {@code null} on every
 *       field. The caller is responsible for content. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param code               natural identifier assigned by Datom
 * @param country            fiscal country (alpha-2 code + name)
 * @param residenceType      fiscal residence category
 * @param vatNumber          country-specific tax identifier
 * @param identificationType document type that supports the VAT
 * @param personType         physical or legal entity
 * @param vatRegime          VAT regime code from Datom auxiliary table (nullable)
 * @param withholdings       IRPF retention rate 0..100 % (nullable)
 * @param taxInvestment      whether the customer triggers reverse charge
 * @param legalName          legal / registered name
 * @param tradeName          trade / commercial name
 * @param activity           open-ended activity classification from Datom
 * @param groupCode          Datom group-membership code (nullable; standalone
 *                           clientes do not belong to a group). See
 *                           {@link GroupCode}.
 */
public record CustomerIdentification(
        Code code,
        Country country,
        ResidenceType residenceType,
        VatNumber vatNumber,
        IdentificationType identificationType,
        PersonType personType,
        VatRegime vatRegime,
        WithholdingRate withholdings,
        boolean taxInvestment,
        LegalName legalName,
        TradeName tradeName,
        Activity activity,
        GroupCode groupCode) {

    public CustomerIdentification {
        // Compact constructor intentionally empty. See ADR-007.
    }

    /**
     * Validated creation from external input (DTO → Domain). Inner VOs
     * MUST be already validated by their own factories — this factory
     * performs only the aggregate-level {@code require()} on the nine
     * mandatory components. If a caller passes a malformed inner VO,
     * its own exception (a {@code DomainException} subclass) propagates
     * up.
     *
     * @return a new {@code CustomerIdentification}
     * @throws InvalidCustomerException if any required field is {@code null}
     */
    public static CustomerIdentification create(
            Code code,
            Country country,
            ResidenceType residenceType,
            VatNumber vatNumber,
            IdentificationType identificationType,
            PersonType personType,
            VatRegime vatRegime,
            WithholdingRate withholdings,
            boolean taxInvestment,
            LegalName legalName,
            TradeName tradeName,
            Activity activity,
            GroupCode groupCode) {
        require(code, "code");
        require(country, "country");
        require(residenceType, "residenceType");
        require(vatNumber, "vatNumber");
        require(identificationType, "identificationType");
        require(personType, "personType");
        require(legalName, "legalName");
        require(tradeName, "tradeName");
        require(activity, "activity");
        // vatRegime / withholdings / groupCode are nullable by design.
        return new CustomerIdentification(
                code, country, residenceType, vatNumber,
                identificationType, personType, vatRegime, withholdings,
                taxInvestment, legalName, tradeName, activity, groupCode);
    }

    private static <T> T require(T value, String fieldName) {
        if (value == null) {
            throw new InvalidCustomerException(fieldName);
        }
        return value;
    }
}