package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.others;

import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntityOthersFields;
import com.digalco.erp.shared.domain.valueobjects.temporal.DateTime;
import com.digalco.erp.shared.domain.valueobjects.temporal.RegistrationDate;

import java.time.LocalDateTime;

public final class ProviderOthersMapper {

    private ProviderOthersMapper() {
    }

    public static void toEntity(ProviderEntity entity, Provider provider) {
        ProviderEntityOthersFields w = entity.getOthersFields();
        LocalDateTime now = LocalDateTime.now();
        w.setTs(now);
        w.setComts(now);
        w.setBloquear(!provider.active());
        w.setObs(provider.notes() != null ? provider.notes() : "");
    }

    public static RegistrationDate toDomainRegistrationDate(ProviderEntityOthersFields others) {
        return new RegistrationDate(DateTime.of(others.getTs()));
    }

    public static String toDomainNotes(ProviderEntityOthersFields others) {
        String obs = others.getObs();
        return (obs == null || obs.isBlank()) ? null : obs;
    }
}
