package com.digalco.erp.shared.application.ports;

import com.digalco.erp.shared.application.projection.FamilyProjection;

import java.util.Optional;

public interface ErpFamilyGateway {

    Optional<FamilyProjection> findByCategoryText(String categoryText);
}
