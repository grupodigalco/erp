package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.application.ports.ErpFamilyGateway;
import com.digalco.erp.shared.application.projection.FamilyProjection;

import java.util.Optional;

public final class FamilyCodeResolver {

    public static final String DEFAULT_FAMILY_CODE = "00001";

    private final ErpFamilyGateway familyGateway;

    public FamilyCodeResolver(ErpFamilyGateway familyGateway) {
        this.familyGateway = familyGateway;
    }

    public String resolve(String categoryText) {
        if (categoryText == null || categoryText.isBlank()) {
            return DEFAULT_FAMILY_CODE;
        }
        Optional<FamilyProjection> hit = familyGateway.findByCategoryText(categoryText);
        return hit.map(FamilyProjection::codfam).orElse(DEFAULT_FAMILY_CODE);
    }
}
