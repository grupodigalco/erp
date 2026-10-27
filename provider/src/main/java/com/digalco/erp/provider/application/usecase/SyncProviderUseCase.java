package com.digalco.erp.provider.application.usecase;

import com.digalco.erp.provider.application.dto.ProviderDto;
import com.digalco.erp.shared.result.Result;

public interface SyncProviderUseCase {
    Result<ProviderDto, ProviderSyncError> execute(ProviderDto dto);
}
