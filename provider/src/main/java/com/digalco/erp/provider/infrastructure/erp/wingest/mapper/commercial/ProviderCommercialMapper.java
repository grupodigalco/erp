package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.commercial;

import com.digalco.erp.provider.domain.valueobjects.ProviderCommercial;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntityCommercial;
import com.digalco.erp.shared.domain.valueobjects.payment.Currency;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;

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
                new AgentName(""),
                TransportType.PAID,
                new ShippingServiceName(commercial.getTippor() == null ? "" : commercial.getTippor()),
                currency);
    }
}
