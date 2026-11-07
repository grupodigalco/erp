package com.digalco.erp.purchase.application.ports;

import com.digalco.erp.shared.domain.valueobjects.identity.Code;

public interface ErpProviderReferenceGateway {

    boolean existsProvider(Code providerCode);
}
