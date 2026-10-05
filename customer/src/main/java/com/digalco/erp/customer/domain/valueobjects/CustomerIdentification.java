package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.customer.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.name.LegalName;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.identity.VatNumber;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate;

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