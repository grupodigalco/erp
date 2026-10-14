package com.digalco.erp.provider.application.ports;

import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.result.Result;

import java.util.Optional;

public interface ErpProviderGateway {

    Optional<Provider> findByCode(Code code);

    Result<Provider, SyncError> sync(Provider provider);
}
