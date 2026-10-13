package com.digalco.erp.provider.domain.valueobjects;

import com.digalco.erp.provider.domain.exception.InvalidProviderException;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.identity.VatNumber;
import com.digalco.erp.shared.domain.valueobjects.name.LegalName;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.tax.FinancialExpenseRate;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;

public record ProviderIdentification(
        Code code,
        Country country,
        ResidenceType residenceType,
        VatNumber vatNumber,
        IdentificationType identificationType,
        PersonType personType,
        VatRegime vatRegime,
        FinancialExpenseRate financialExpenseRate,
        boolean taxInvestment,
        LegalName legalName,
        TradeName tradeName) {

    public ProviderIdentification {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static ProviderIdentification create(
            Code code,
            Country country,
            ResidenceType residenceType,
            VatNumber vatNumber,
            IdentificationType identificationType,
            PersonType personType,
            VatRegime vatRegime,
            FinancialExpenseRate financialExpenseRate,
            boolean taxInvestment,
            LegalName legalName,
            TradeName tradeName) {
        require(code, "code");
        require(country, "country");
        require(residenceType, "residenceType");
        require(vatNumber, "vatNumber");
        require(identificationType, "identificationType");
        require(personType, "personType");
        require(legalName, "legalName");
        require(tradeName, "tradeName");
        return new ProviderIdentification(
                code, country, residenceType, vatNumber,
                identificationType, personType, vatRegime, financialExpenseRate,
                taxInvestment, legalName, tradeName);
    }

    private static <T> T require(T value, String fieldName) {
        if (value == null) {
            throw new InvalidProviderException(fieldName);
        }
        return value;
    }
}