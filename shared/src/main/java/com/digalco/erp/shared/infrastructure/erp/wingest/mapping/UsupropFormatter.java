package com.digalco.erp.shared.infrastructure.erp.wingest.mapping;

import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;

public final class UsupropFormatter {

    private UsupropFormatter() {
    }

    public static String format(String legalName,
                                String streetLine,
                                String postalCode,
                                String city,
                                PostalCodeProjection projection) {
        return String.join("\n",
                MappingUtils.nz(legalName),
                MappingUtils.nz(streetLine),
                MappingUtils.nz(line3(postalCode, city)),
                MappingUtils.nz(line4(projection)));
    }

    private static String line3(String postalCode, String city) {
        return MappingUtils.nz(postalCode) + " " + MappingUtils.nz(city);
    }

    private static String line4(PostalCodeProjection projection) {
        if (projection == null) {
            return "";
        }
        return projection.province() + " (" + projection.country() + ")";
    }
}
