package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.address;

import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityAddress;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.ColumnResolvers;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.MappingUtils;
import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;

public final class PostalCodeProjectionResolver {

    private PostalCodeProjectionResolver() {
    }

    // Read-path projection: only resolve postal when billingAddress has a
    // non-blank codpos (write path stores "" for absent address). On empty
    // lookup (legacy postal removed from Wingest's reference table) we
    // pass null — the read path never fails on stale reference data.
    public static PostalCodeProjection resolve(CustomerEntity entity,
                                               ErpPostalCodeGateway postalGateway) {
        CustomerEntityAddress address = entity.getAddress();
        String codpos = address != null ? MappingUtils.nz(address.getCodpos()) : "";
        if (codpos.isEmpty()) {
            return null;
        }
        Country country = new Country(ColumnResolvers.resolveCountryCode(entity), null);
        return postalGateway.findByFullCode(country, codpos).orElse(null);
    }
}