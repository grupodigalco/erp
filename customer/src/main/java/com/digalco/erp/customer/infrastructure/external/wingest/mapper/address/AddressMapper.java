package com.digalco.erp.customer.infrastructure.external.wingest.mapper.address;

import com.digalco.erp.customer.domain.valueobjects.CustomerAddress;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntityAddress;
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.AddressFormatter;
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.MappingUtils;
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.identification.CountryColumnResolver;
import com.digalco.erp.shared.domain.valueobjects.City;
import com.digalco.erp.shared.domain.valueobjects.PostalCode;
import com.digalco.erp.shared.domain.valueobjects.Province;
import com.digalco.erp.shared.domain.valueobjects.StreetName;
import com.digalco.erp.shared.infrastructure.external.projection.PostalCodeProjection;

public final class AddressMapper {

    private static final int CAL2_MAX = 100;
    private static final int POB_MAX = 50;
    private static final int ESTADO_MAX = 25;
    private static final int PAIS_MAX = 25;

    private AddressMapper() {
    }

    public static void toEntity(CustomerEntity entity,
                                CustomerAddress address,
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
                address.apartment()     == null ? null : address.apartment().value()));
        w.setCal2(MappingUtils.truncate(address.city().value(), CAL2_MAX));
        w.setCodpos(address.postalCode().value());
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

    public static CustomerAddress toDomain(CustomerEntity entity, PostalCodeProjection projection) {
        CustomerEntityAddress w = entity.getAddress();
        String provinceSource = projection != null ? projection.province() : w.getEstado();
        return new CustomerAddress(
                null,
                new StreetName(MappingUtils.nz(w.getCal1())),
                null,
                null,
                null,
                new City(MappingUtils.nz(w.getCal2())),
                new PostalCode(MappingUtils.nz(w.getCodpos())),
                new Province(MappingUtils.nz(provinceSource)),
                CountryColumnResolver.resolveCountry(entity, projection));
    }
}