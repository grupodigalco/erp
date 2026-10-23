package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.commercial;

import com.digalco.erp.provider.domain.valueobjects.ProviderCommercial;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntityCommercial;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;

public final class ProviderCommercialMapper {

    private ProviderCommercialMapper() {
    }

    public static void toEntity(ProviderEntity entity, ProviderCommercial commercial) {
        ProviderEntityCommercial w = entity.getCommercial();
        w.setTippor(commercial.shippingService().value());
        w.setEstiso(ProviderIsoStatusColumnTranslator.toColumn(commercial.isoStatus()));
        w.setAcreedor(ProviderProviderTypeColumnResolver.toColumn(commercial.providerType()));
    }

    public static ProviderCommercial toDomain(ProviderEntityCommercial commercial, Currency currency) {
        return new ProviderCommercial(
                ProviderProviderTypeColumnResolver.toDomain(commercial.isAcreedor()),
                ProviderIsoStatusColumnTranslator.toDomain(commercial.getEstiso()),
                // The read path has no ERP source for the agent: absence is null, never an empty value object (ADR-007).
                AgentName.create(null),
                TransportType.PAID,
                ShippingServiceName.create(MappingUtils.nullIfBlank(commercial.getTippor())),
                currency);
    }
}
