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