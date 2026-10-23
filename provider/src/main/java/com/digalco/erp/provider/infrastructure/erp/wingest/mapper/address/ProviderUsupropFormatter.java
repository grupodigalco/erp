package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.address;

import com.digalco.erp.provider.infrastructure.erp.wingest.mapper.MappingUtils;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;

public final class ProviderUsupropFormatter {

    private ProviderUsupropFormatter() {
    }

    public static String format(String legalName,
                                String call1,
                                String postalCode,
                                String city,
                                PostalCodeProjection projection) {
        return String.join("\n",
                MappingUtils.nz(legalName),
                MappingUtils.nz(call1),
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
