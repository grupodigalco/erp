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
 * customer's identity in the domain: external code, country, residence,
 * VAT number, identification type, person type, tax regime, withholdings,
 * legal name, trade name and activity.
 * <p>
 * The compact constructor rejects any {@code null} component by throwing
 * {@link InvalidCustomerException} with the offending field name. The
 * inner VOs ({@link Code}, {@link VatNumber}, {@link LegalName},
 * {@link TradeName}, {@link VatRegime}, {@link Activity}) are expected to
 * be <em>already validated</em> by their own factories — this class does
 * not re-check their invariants. If a caller passes a malformed inner VO,
 * its own exception (a {@code DomainException} subclass) propagates up.
 *
 * @param code               natural identifier assigned by Datom
 * @param countryCode        issuing country (fiscal)
 * @param residenceType      fiscal residence category
 * @param vatNumber          country-specific tax identifier
 * @param identificationType document type that supports the VAT
 * @param personType         physical or legal entity
 * @param vatRegime          VAT regime code from Datom auxiliary table (nullable)
 * @param withholdings       IRPF retention rate 0..100 % (nullable,
 *                            validated by {@link WithholdingRate})
 * @param legalName          legal / registered name
 * @param tradeName          trade / commercial name
 * @param activity           open-ended activity classification from Datom
 *                            (validated by {@link Activity})
 */
public record CustomerIdentification(
        Code code,
        Country countryCode,
        ResidenceType residenceType,
        VatNumber vatNumber,
        IdentificationType identificationType,
        PersonType personType,
        VatRegime vatRegime,
        WithholdingRate withholdings,
        LegalName legalName,
        TradeName tradeName,
        Activity activity) {

    public CustomerIdentification {
        require(code, "code");
        require(countryCode, "countryCode");
        require(residenceType, "residenceType");
        require(vatNumber, "vatNumber");
        require(identificationType, "identificationType");
        require(personType, "personType");
        require(legalName, "legalName");
        require(tradeName, "tradeName");
        require(activity, "activity");
        // vatRegime and withholdings are optional (nullable is allowed).
    }

    /**
     * Factory mirroring the canonical record constructor. Reserved as a seam
     * to add orchestration logic later without breaking existing call sites.
     * Inner VOs MUST be already validated.
     *
     * @param code               natural identifier assigned by Datom
     * @param countryCode        issuing country (fiscal)
     * @param residenceType      fiscal residence category
     * @param vatNumber          country-specific tax identifier
     * @param identificationType document type that supports the VAT
     * @param personType         physical or legal entity
     * @param vatRegime          VAT regime code from Datom auxiliary table
     *                            (nullable; validated by {@link VatRegime})
     * @param withholdings       IRPF retention rate 0..100 %
     *                            (nullable; validated by
     *                            {@link WithholdingRate})
     * @param legalName          legal / registered name
     * @param tradeName          trade / commercial name
     * @param activity           open-ended activity classification from Datom
     *                            (validated by {@link Activity})
     * @return a new {@code CustomerIdentification}
     * @throws InvalidCustomerException if any required field is {@code null}
     */
    public static CustomerIdentification create(
            Code code,
            Country countryCode,
            ResidenceType residenceType,
            VatNumber vatNumber,
            IdentificationType identificationType,
            PersonType personType,
            VatRegime vatRegime,
            WithholdingRate withholdings,
            LegalName legalName,
            TradeName tradeName,
            Activity activity) {
        require(code, "code");
        require(countryCode, "countryCode");
        require(residenceType, "residenceType");
        require(vatNumber, "vatNumber");
        require(identificationType, "identificationType");
        require(personType, "personType");
        require(legalName, "legalName");
        require(tradeName, "tradeName");
        require(activity, "activity");
        // vatRegime / withholdings are nullable by design.
        return new CustomerIdentification(
                code, countryCode, residenceType, vatNumber,
                identificationType, personType, vatRegime, withholdings,
                legalName, tradeName, activity);
    }

    private static <T> T require(T value, String fieldName) {
        if (value == null) {
            throw new InvalidCustomerException(fieldName);
        }
        return value;
    }
}
