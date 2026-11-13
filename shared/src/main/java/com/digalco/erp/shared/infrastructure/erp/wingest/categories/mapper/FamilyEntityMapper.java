package com.digalco.erp.shared.infrastructure.erp.wingest.categories.mapper;

import com.digalco.erp.shared.application.projection.CategoryProjection;
import com.digalco.erp.shared.domain.valueobjects.category.CategoryCode;
import com.digalco.erp.shared.infrastructure.erp.wingest.categories.entity.FamilyEntity;
import java.util.Objects;

public final class FamilyEntityMapper {

    private FamilyEntityMapper() {
    }

    public static CategoryProjection toProjection(FamilyEntity e) {
        Objects.requireNonNull(e, "FamilyEntity must not be null");

        // The persisted CODFAM is a char(5): it is trimmed before it is projected and
        // rebuilt through the bypass constructor, because the row is already stored and
        // a legacy family must still load (ADR-007 §3.1).
        CategoryCode codfam = new CategoryCode(safeTrim(e.getCodfam()));
        return new CategoryProjection(
                codfam,
                e.getDes(),
                e.getDesadi());
    }

    private static String safeTrim(String value) {
        return value == null ? null : value.trim();
    }
}
