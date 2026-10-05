package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityIdentification;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.MappingUtils;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;

public final class CountryColumnResolver {

    private static final String SPAIN_CODE = "ES"; // duplicated literal — see design.md §6 #1 and ADR-009 §3.2

    public static CountryCode resolveCountryCode(CustomerEntity entity) {
        CustomerEntityIdentification id = entity.getIdentification();
        Integer tipivacl2 = id.getTipivacl2();
        String cif = id.getCif();
        if (tipivacl2 == null || tipivacl2 == 1 || tipivacl2 == 4) {
            return new CountryCode(SPAIN_CODE);
        }
        if (cif == null || cif.length() < 2) {
            return new CountryCode(SPAIN_CODE);
        }
        return new CountryCode(cif.substring(0, 2));
    }

    public static Country resolveCountry(CustomerEntity entity, PostalCodeProjection postalProjection) {
        if (postalProjection != null) {
            return new Country(
                    new CountryCode(postalProjection.countryCode()),
                    postalProjection.country());
        }
        String persistedPais = (entity.getAddress() != null)
                ? MappingUtils.nz(entity.getAddress().getPais())
                : "";
        String name = persistedPais.isEmpty() ? null : persistedPais;
        return new Country(new CountryCode(SPAIN_CODE), name);
    }

    private CountryColumnResolver() {
    }
}