package com.digalco.erp.shared.infrastructure.external.wingest.postalcodes.mapper;

import com.digalco.erp.shared.infrastructure.external.wingest.postalcodes.entity.PostalCodesEntity;
import com.digalco.erp.shared.infrastructure.external.projection.PostalCodeProjection;

public final class PostalCodesEntityMapper {

    private PostalCodesEntityMapper() {
    }

    public static PostalCodeProjection toProjection(PostalCodesEntity e) {
        String codpos = safeTrim(e.getCodpos());
        String codpais = safeTrim(e.getCodpais());
        String pais = safeTrim(e.getCountry());
        return new PostalCodeProjection(
                codpos,
                e.getPob(),
                e.getProv(),
                pais,
                codpais);
    }

    private static String safeTrim(String value) {
        return value == null ? null : value.trim();
    }
}
