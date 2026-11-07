package com.digalco.erp.purchase.application.ports;

import com.digalco.erp.purchase.domain.model.vo.ProviderCode;

public interface ErpProviderReferenceGateway {

    boolean existsProvider(ProviderCode providerCode);
}
