package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.address;

import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityAddress;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.ColumnResolvers;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.MappingUtils;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;

public final class PostalCodeProjectionResolver {

    private PostalCodeProjectionResolver() {
    }

    // Read-path projection: only resolve postal when billingAddress has a
    // non-blank codpos (write path stores "" for absent address). The lookup
    // goes through LocatePostalCodeUseCase — the same entry point the write
    // path uses — so the postal-code rules live in exactly one place. On an
    // empty lookup we pass null: the read path never fails on stale
    // reference data.
    public static PostalCodeProjection resolve(CustomerEntity entity,
                                               LocatePostalCodeUseCase locatePostalCodeUseCase) {
        CustomerEntityAddress address = entity.getAddress();
        String codpos = address != null ? MappingUtils.nz(address.getCodpos()) : "";
        if (codpos.isEmpty()) {
            return null;
        }
        Country country = new Country(ColumnResolvers.resolveCountryCode(entity), null);
        Result<PostalCodeProjection, PostalCodeError> result =
                locatePostalCodeUseCase.locate(country, codpos);
        return result instanceof Result.Ok<PostalCodeProjection, PostalCodeError> ok ? ok.value() : null;
    }
}
