package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.address;

import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntityAddress;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.shared.domain.valueobjects.address.City;
import com.digalco.erp.shared.domain.valueobjects.address.PostalCode;
import com.digalco.erp.shared.domain.valueobjects.address.Province;
import com.digalco.erp.shared.domain.valueobjects.address.StreetName;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.infrastructure.erp.mapping.CountryProjectionResolver;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;
import com.digalco.erp.shared.infrastructure.erp.wingest.identification.CountryCodeResolver;
import com.digalco.erp.shared.infrastructure.erp.wingest.mapping.AddressFormatter;
import com.digalco.erp.shared.infrastructure.erp.wingest.mapping.UsupropFormatter;

public final class ProviderAddressMapper {

    // Cap mirrors @Column(length=100) on ProviderEntityAddress.call1
    public static final int CALL1_MAX = 100;

    // Cap mirrors @Column(length=100) on ProviderEntityAddress.call2
    private static final int CALL2_MAX = 100;

    private ProviderAddressMapper() {
    }

    public static void toEntity(ProviderEntity entity,
                                Address address,
                                PostalCodeProjection projection) {
        if (address == null) {
            return;
        }
        ProviderEntityAddress w = entity.getAddress();
        w.setCall1(AddressFormatter.formatStreet(
                address.streetType()    == null ? null : address.streetType().value(),
                address.streetName()    == null ? null : address.streetName().value(),
                address.streetNumber()  == null ? null : address.streetNumber().value(),
                address.floor()         == null ? null : address.floor().value(),
                address.apartment()     == null ? null : address.apartment().value(),
                CALL1_MAX));
        w.setCall2(MappingUtils.truncate(address.city().value(), CALL2_MAX));
        String postalCode = projection != null
                ? projection.postalCode()
                : address.postalCode().value();
        w.setCodpos(postalCode);
        w.setUsuprop(UsupropFormatter.format(
                entity.getIdentification().getNom(),
                w.getCall1(),
                address.postalCode().value(),
                address.city().value(),
                projection));
    }

    public static Address toDomain(ProviderEntity entity, PostalCodeProjection projection) {
        ProviderEntityAddress w = entity.getAddress();
        // The provider address has no province column: absence is null, never an empty value object.
        String provinceSource = projection != null ? projection.province() : null;
        return new Address(
                null,
                MappingUtils.valueObjectOrNull(w.getCall1(), StreetName::create),
                null,
                null,
                null,
                MappingUtils.valueObjectOrNull(w.getCall2(), City::create),
                MappingUtils.valueObjectOrNull(w.getCodpos(), PostalCode::create),
                MappingUtils.valueObjectOrNull(provinceSource, Province::create),
                toDomainCountry(entity, projection));
    }

    static Country toDomainCountry(ProviderEntity entity, PostalCodeProjection projection) {
        if (projection != null) {
            return CountryProjectionResolver.toCountry(projection);
        }
        Integer tipivacl2 = entity.getIdentification().getTipivacl2();
        String cif = entity.getIdentification().getCif();
        return new Country(CountryCodeResolver.resolve(tipivacl2, cif), null);
    }
}
