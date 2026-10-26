package com.digalco.erp.shared.application.ports;

import com.digalco.erp.shared.application.projection.CategoryProjection;

import java.util.Optional;

public interface ErpCategoryGateway {

    Optional<CategoryProjection> findByCategoryText(String categoryText);
}
