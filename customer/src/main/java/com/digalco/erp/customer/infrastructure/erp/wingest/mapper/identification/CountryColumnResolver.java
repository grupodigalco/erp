package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityIdentification;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;
import com.digalco.erp.shared.infrastructure.erp.projection.CountryProjectionResolver;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import com.digalco.erp.shared.infrastructure.erp.wingest.identification.CountryCodeResolver;

public final class CountryColumnResolver {

    public static CountryCode resolveCountryCode(CustomerEntity entity) {
        CustomerEntityIdentification id = entity.getIdentification();
        return CountryCodeResolver.resolve(id.getTipivacl2(), id.getCif());
    }

    public static Country resolveCountry(CustomerEntity entity, PostalCodeProjection postalProjection) {
        if (postalProjection != null) {
            return CountryProjectionResolver.toCountry(postalProjection);
        }
        String persistedPais = (entity.getAddress() != null)
                ? MappingUtils.nz(entity.getAddress().getPais())
                : "";
        String name = persistedPais.isEmpty() ? null : persistedPais;
        return new Country(CountryCode.SPAIN, name);
    }

    private CountryColumnResolver() {
    }
}