package com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.mapper;

import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.entity.PostalCodesEntity;

public final class PostalCodesEntityMapper {

    private PostalCodesEntityMapper() {
    }

    public static PostalCodeProjection toProjection(PostalCodesEntity e) {
        String postalCode = safeTrim(e.getCodpos());
        String codpais = safeTrim(e.getCodpais());
        String pais = safeTrim(e.getCountry());
        return new PostalCodeProjection(
                postalCode,
                e.getPob(),
                e.getProv(),
                pais,
                codpais);
    }

    private static String safeTrim(String value) {
        return value == null ? null : value.trim();
    }
}
