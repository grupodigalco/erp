package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.application.ports.ErpCategoryGateway;
import com.digalco.erp.shared.application.projection.CategoryProjection;

import java.util.Optional;

public final class CategoryCodeResolver {

    public static final String DEFAULT_CATEGORY_CODE = "00001";

    private final ErpCategoryGateway categoryGateway;

    public CategoryCodeResolver(ErpCategoryGateway categoryGateway) {
        this.categoryGateway = categoryGateway;
    }

    public String resolve(String categoryText) {
        if (categoryText == null || categoryText.isBlank()) {
            return DEFAULT_CATEGORY_CODE;
        }
        Optional<CategoryProjection> hit = categoryGateway.findByCategoryText(categoryText);
        return hit.map(CategoryProjection::code).orElse(DEFAULT_CATEGORY_CODE);
    }
}
