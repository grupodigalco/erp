package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.valueobjects.Code;
import com.digalco.erp.shared.domain.valueobjects.CountryCode;
import com.digalco.erp.shared.domain.valueobjects.LegalName;
import com.digalco.erp.shared.domain.valueobjects.TradeName;
import com.digalco.erp.shared.domain.valueobjects.VatNumber;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Composite value object that groups every attribute that defines the
 * customer's identity in the domain: external code, country, residence,
 * VAT number, identification type, person type, tax regime, withholdings,
 * legal name and trade name.
 * <p>
 * The compact constructor rejects any {@code null} component by throwing
 * {@link InvalidCustomerException} with the offending field name. The
 * inner VOs ({@link Code}, {@link VatNumber}, {@link LegalName},
 * {@link TradeName}) are expected to be <em>already validated</em> by their
 * own factories — this class does not re-check their invariants. If a
 * caller passes a malformed inner VO, its own exception (a
 * {@code DomainException} subclass) propagates up.
 *
 * @param code               natural identifier assigned by Datom
 * @param countryCode        issuing country (fiscal)
 * @param residenceType      fiscal residence category
 * @param vatNumber          country-specific tax identifier
 * @param identificationType document type that supports the VAT
 * @param personType         physical or legal entity
 * @param vatRegime          VAT regime code from Datom (free-form, 2 chars)
 * @param withholdings       IRPF withholding percentage (nullable, free-form)
 * @param legalName          legal / registered name
 * @param tradeName          trade / commercial name
 */
public record CustomerIdentification(
        Code code,
        CountryCode countryCode,
        ResidenceType residenceType,
        VatNumber vatNumber,
        IdentificationType identificationType,
        PersonType personType,
        String vatRegime,
        BigDecimal withholdings,
        LegalName legalName,
        TradeName tradeName) {

    public CustomerIdentification {
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(countryCode, "countryCode");
        Objects.requireNonNull(residenceType, "residenceType");
        Objects.requireNonNull(vatNumber, "vatNumber");
        Objects.requireNonNull(identificationType, "identificationType");
        Objects.requireNonNull(personType, "personType");
        Objects.requireNonNull(legalName, "legalName");
        Objects.requireNonNull(tradeName, "tradeName");
        // vatRegime and withholdings are optional (nullable is allowed).
    }

    /**
     * Canonical factory. Delegates to the record constructor after null-checking
     * every required field. Inner VOs MUST be already validated.
     *
     * @param code               natural identifier assigned by Datom
     * @param countryCode        issuing country (fiscal)
     * @param residenceType      fiscal residence category
     * @param vatNumber          country-specific tax identifier
     * @param identificationType document type that supports the VAT
     * @param personType         physical or legal entity
     * @param vatRegime          VAT regime code from Datom (nullable)
     * @param withholdings       IRPF withholding percentage (nullable)
     * @param legalName          legal / registered name
     * @param tradeName          trade / commercial name
     * @return a new {@code CustomerIdentification}
     * @throws InvalidCustomerException if any required field is {@code null}
     */
    public static CustomerIdentification of(
            Code code,
            CountryCode countryCode,
            ResidenceType residenceType,
            VatNumber vatNumber,
            IdentificationType identificationType,
            PersonType personType,
            String vatRegime,
            BigDecimal withholdings,
            LegalName legalName,
            TradeName tradeName) {
        require(code, "code");
        require(countryCode, "countryCode");
        require(residenceType, "residenceType");
        require(vatNumber, "vatNumber");
        require(identificationType, "identificationType");
        require(personType, "personType");
        require(legalName, "legalName");
        require(tradeName, "tradeName");
        // vatRegime / withholdings are nullable by design.
        return new CustomerIdentification(
                code, countryCode, residenceType, vatNumber,
                identificationType, personType, vatRegime, withholdings,
                legalName, tradeName);
    }

    private static <T> T require(T value, String fieldName) {
        if (value == null) {
            throw new InvalidCustomerException(fieldName);
        }
        return value;
    }
}