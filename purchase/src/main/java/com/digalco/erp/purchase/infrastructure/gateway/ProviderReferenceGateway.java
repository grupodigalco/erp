package com.digalco.erp.purchase.infrastructure.gateway;

import com.digalco.erp.purchase.application.ports.ErpPurchaseProviderReferenceGateway;
import com.digalco.erp.provider.application.usecase.LocateProviderUseCase;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// The provider reference is resolved through the public application API of the module that owns
// the provider table, so this adapter never talks to the external ERP and it is not bound to the
// vendor selector: it exists whatever the active adapter is (ADR-048).
@Component
public class ProviderReferenceGateway implements ErpPurchaseProviderReferenceGateway {

    private static final Logger log = LoggerFactory.getLogger(ProviderReferenceGateway.class);

    private final LocateProviderUseCase locateProviderUseCase;

    public ProviderReferenceGateway(LocateProviderUseCase locateProviderUseCase) {
        this.locateProviderUseCase = locateProviderUseCase;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsProvider(Code providerCode) {
        log.debug("existsProvider providerCode={}", providerCode.value());
        return locateProviderUseCase.existsByCode(providerCode);
    }
}
