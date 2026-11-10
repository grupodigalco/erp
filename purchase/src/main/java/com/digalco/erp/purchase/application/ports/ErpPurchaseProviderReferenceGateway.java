package com.digalco.erp.purchase.application.ports;

import com.digalco.erp.shared.domain.valueobjects.identity.Code;

public interface ErpPurchaseProviderReferenceGateway {

    boolean existsProvider(Code providerCode);
}
