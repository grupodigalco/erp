package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.application.ports.ErpCategoryGateway;
import com.digalco.erp.shared.application.projection.CategoryProjection;
import com.digalco.erp.shared.domain.valueobjects.category.CategoryCode;

import java.util.Optional;

public final class CategoryCodeResolver {

    public static final CategoryCode DEFAULT_CATEGORY_CODE = CategoryCode.create("00001");

    private final ErpCategoryGateway categoryGateway;

    public CategoryCodeResolver(ErpCategoryGateway categoryGateway) {
        this.categoryGateway = categoryGateway;
    }

    public CategoryCode resolve(String categoryText) {
        if (categoryText == null || categoryText.isBlank()) {
            return DEFAULT_CATEGORY_CODE;
        }
        Optional<CategoryProjection> hit = categoryGateway.findByCategoryText(categoryText);
        return hit.map(CategoryProjection::code).orElse(DEFAULT_CATEGORY_CODE);
    }
}
