package com.digalco.erp.shared.application.projection;

import com.digalco.erp.shared.domain.valueobjects.category.CategoryCode;

public record CategoryProjection(
        CategoryCode code,
        String name,
        String description) {
}
