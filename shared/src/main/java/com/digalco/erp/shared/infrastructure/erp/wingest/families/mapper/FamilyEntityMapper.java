package com.digalco.erp.shared.infrastructure.erp.wingest.families.mapper;

import com.digalco.erp.shared.application.projection.FamilyProjection;
import com.digalco.erp.shared.infrastructure.erp.wingest.families.entity.FamilyEntity;
import java.util.Objects;

public final class FamilyEntityMapper {

    private FamilyEntityMapper() {
    }

    public static FamilyProjection toProjection(FamilyEntity e) {
        Objects.requireNonNull(e, "FamilyEntity must not be null");

        String codfam = safeTrim(e.getCodfam());
        return new FamilyProjection(
                codfam,
                e.getDes(),
                e.getDesadi());
    }

    private static String safeTrim(String value) {
        return value == null ? null : value.trim();
    }
}
