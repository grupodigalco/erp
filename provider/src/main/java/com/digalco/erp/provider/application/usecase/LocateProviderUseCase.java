package com.digalco.erp.provider.application.usecase;

import com.digalco.erp.shared.domain.valueobjects.identity.Code;

public interface LocateProviderUseCase {

    boolean existsByCode(Code code);
}
