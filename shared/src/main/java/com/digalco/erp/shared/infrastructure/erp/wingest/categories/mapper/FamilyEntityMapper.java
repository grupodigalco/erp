package com.digalco.erp.shared.infrastructure.erp.wingest.categories.mapper;

import com.digalco.erp.shared.application.projection.CategoryProjection;
import com.digalco.erp.shared.infrastructure.erp.wingest.categories.entity.FamilyEntity;
import java.util.Objects;

public final class FamilyEntityMapper {

    private FamilyEntityMapper() {
    }

    public static CategoryProjection toProjection(FamilyEntity e) {
        Objects.requireNonNull(e, "FamilyEntity must not be null");

        String codfam = safeTrim(e.getCodfam());
        return new CategoryProjection(
                codfam,
                e.getDes(),
                e.getDesadi());
    }

    private static String safeTrim(String value) {
        return value == null ? null : value.trim();
    }
}
