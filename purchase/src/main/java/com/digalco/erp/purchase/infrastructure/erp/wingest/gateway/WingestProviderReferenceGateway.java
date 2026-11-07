package com.digalco.erp.purchase.infrastructure.erp.wingest.gateway;

import com.digalco.erp.provider.application.usecase.LocateProviderUseCase;
import com.digalco.erp.purchase.application.ports.ErpProviderReferenceGateway;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
public class WingestProviderReferenceGateway implements ErpProviderReferenceGateway {

    private static final Logger log = LoggerFactory.getLogger(WingestProviderReferenceGateway.class);

    private final LocateProviderUseCase locateProviderUseCase;

    public WingestProviderReferenceGateway(LocateProviderUseCase locateProviderUseCase) {
        this.locateProviderUseCase = locateProviderUseCase;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsProvider(Code providerCode) {
        log.debug("existsProvider providerCode={}", providerCode.value());
        return locateProviderUseCase.existsByCode(providerCode);
    }
}
