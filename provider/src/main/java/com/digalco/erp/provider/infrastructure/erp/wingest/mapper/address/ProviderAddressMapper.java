package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.address;

import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntityAddress;
import com.digalco.erp.provider.infrastructure.erp.wingest.mapper.AddressFormatter;
import com.digalco.erp.provider.infrastructure.erp.wingest.mapper.MappingUtils;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.shared.domain.valueobjects.address.City;
import com.digalco.erp.shared.domain.valueobjects.address.PostalCode;
import com.digalco.erp.shared.domain.valueobjects.address.Province;
import com.digalco.erp.shared.domain.valueobjects.address.StreetName;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;

public final class ProviderAddressMapper {

    private static final int CAL2_MAX = 100;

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
                address.apartment()     == null ? null : address.apartment().value()));
        w.setCall2(MappingUtils.truncate(address.city().value(), CAL2_MAX));
        String postalCode = projection != null
                ? projection.codpos()
                : address.postalCode().value();
        w.setCodpos(postalCode);
        w.setUsuprop(ProviderUsupropFormatter.format(
                entity.getIdentification().getNom(),
                w.getCall1(),
                address.postalCode().value(),
                address.city().value(),
                projection));
    }

    public static Address toDomain(ProviderEntity entity, PostalCodeProjection projection) {
        ProviderEntityAddress w = entity.getAddress();
        String provinceSource = projection != null ? projection.province() : "";
        return new Address(
                null,
                new StreetName(MappingUtils.nz(w.getCall1())),
                null,
                null,
                null,
                new City(MappingUtils.nz(w.getCall2())),
                new PostalCode(MappingUtils.nz(w.getCodpos())),
                new Province(MappingUtils.nz(provinceSource)),
                resolveCountry(entity, projection));
    }

    static Country resolveCountry(ProviderEntity entity, PostalCodeProjection projection) {
        if (projection != null) {
            return new Country(
                    new CountryCode(projection.countryCode()),
                    projection.country());
        }
        Integer tipivacl2 = entity.getIdentification().getTipivacl2();
        String cif = entity.getIdentification().getCif();
        if (tipivacl2 == null || tipivacl2 == 1 || tipivacl2 == 4) {
            return new Country(CountryCode.SPAIN, null);
        }
        if (cif == null || cif.length() < 2) {
            return new Country(CountryCode.SPAIN, null);
        }
        return new Country(new CountryCode(cif.substring(0, 2)), null);
    }
}
