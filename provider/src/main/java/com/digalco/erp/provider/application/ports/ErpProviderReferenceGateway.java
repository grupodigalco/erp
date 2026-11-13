package com.digalco.erp.provider.application.ports;

import com.digalco.erp.shared.domain.valueobjects.identity.Code;

public interface ErpProviderReferenceGateway {

    boolean existsByCode(Code code);
}
