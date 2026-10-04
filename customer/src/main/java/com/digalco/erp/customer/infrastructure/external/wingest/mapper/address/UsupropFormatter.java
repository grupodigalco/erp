package com.digalco.erp.customer.infrastructure.external.wingest.mapper.address;

import com.digalco.erp.customer.infrastructure.external.wingest.mapper.MappingUtils;
import com.digalco.erp.shared.infrastructure.external.projection.PostalCodeProjection;

public final class UsupropFormatter {

    private UsupropFormatter() {
    }

    public static String format(String legalName,
                                String cal1,
                                String postalCode,
                                String city,
                                PostalCodeProjection projection) {
        return String.join("\n",
                MappingUtils.nz(legalName),
                MappingUtils.nz(cal1),
                MappingUtils.nz(line3(postalCode, city)),
                MappingUtils.nz(line4(projection)));
    }

    private static String line3(String postalCode, String city) {
        return postalCode + " " + city;
    }

    private static String line4(PostalCodeProjection projection) {
        if (projection == null) {
            return "";
        }
        return projection.province() + " (" + projection.country() + ")";
    }
}