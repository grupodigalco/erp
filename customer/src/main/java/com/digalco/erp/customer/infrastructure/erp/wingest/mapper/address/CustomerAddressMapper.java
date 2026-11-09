package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.address;

import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityAddress;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification.CountryColumnResolver;
import com.digalco.erp.shared.domain.valueobjects.address.City;
import com.digalco.erp.shared.domain.valueobjects.address.PostalCode;
import com.digalco.erp.shared.domain.valueobjects.address.Province;
import com.digalco.erp.shared.domain.valueobjects.address.StreetName;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;
import com.digalco.erp.shared.infrastructure.erp.wingest.mapping.AddressFormatter;
import com.digalco.erp.shared.infrastructure.erp.wingest.mapping.UsupropFormatter;

public final class CustomerAddressMapper {

    // Cap mirrors @Column(length=100) on CustomerEntityAddress.cal1
    public static final int CAL1_MAX = 100;

    private static final int CAL2_MAX = 100;
    private static final int POB_MAX = 50;
    private static final int ESTADO_MAX = 25;
    private static final int PAIS_MAX = 25;

    private CustomerAddressMapper() {
    }

    public static void toEntity(CustomerEntity entity,
                                Address address,
                                PostalCodeProjection projection,
                                CustomerIdentification identification) {
        if (address == null) {
            return;
        }
        CustomerEntityAddress w = entity.getAddress();
        w.setCal1(AddressFormatter.formatStreet(
                address.streetType()    == null ? null : address.streetType().value(),
                address.streetName()    == null ? null : address.streetName().value(),
                address.streetNumber()  == null ? null : address.streetNumber().value(),
                address.floor()         == null ? null : address.floor().value(),
                address.apartment()     == null ? null : address.apartment().value(),
                CAL1_MAX));
        w.setCal2(MappingUtils.truncate(address.city().value(), CAL2_MAX));
        String postalCode = projection != null
                ? projection.postalCode()
                : address.postalCode().value();
        w.setCodpos(postalCode);
        // CODPAIS is a residual field in Wingest: it is always 0 and the country
        // comes from the postal code (poblacio). The mapper must not write it.
        if (projection != null) {
            w.setPob(MappingUtils.truncate(projection.city(), POB_MAX));
            w.setEstado(MappingUtils.truncate(projection.province(), ESTADO_MAX));
            w.setPais(MappingUtils.truncate(projection.country(), PAIS_MAX));
        }
        w.setUsuprop(UsupropFormatter.format(
                identification.legalName().value(),
                w.getCal1(),
                address.postalCode().value(),
                address.city().value(),
                projection));
    }

    public static Address toDomain(CustomerEntity entity, PostalCodeProjection projection) {
        CustomerEntityAddress w = entity.getAddress();
        String provinceSource = projection != null ? projection.province() : w.getEstado();
        return new Address(
                null,
                MappingUtils.valueObjectOrNull(w.getCal1(), StreetName::create),
                null,
                null,
                null,
                MappingUtils.valueObjectOrNull(w.getCal2(), City::create),
                MappingUtils.valueObjectOrNull(w.getCodpos(), PostalCode::create),
                MappingUtils.valueObjectOrNull(provinceSource, Province::create),
                CountryColumnResolver.resolveCountry(entity, projection));
    }
}