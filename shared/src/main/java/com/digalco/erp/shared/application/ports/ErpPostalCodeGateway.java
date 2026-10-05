package com.digalco.erp.shared.application.ports;

import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;

import java.util.Optional;

public interface ErpPostalCodeGateway {

    Optional<PostalCodeProjection> findByFullCode(Country country, String postalCode);

    Optional<PostalCodeProjection> findByPrefix(Country country, String prefixTwoDigits);

    Optional<PostalCodeProjection> findByCountry(Country country);
}
