package com.digalco.erp.shared.application.ports;

import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;

import java.util.Optional;

public interface ErpPostalCodeGateway {

    Optional<PostalCodeProjection> findByCodeContaining(Country country, String postalCode);

    Optional<PostalCodeProjection> findByCountry(Country country);
}
