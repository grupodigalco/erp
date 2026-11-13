package com.digalco.erp.provider.domain.valueobjects;

import com.digalco.erp.provider.domain.exception.InvalidProviderException;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;

public record ProviderCommercial(
        ProviderType providerType,
        IsoStatus isoStatus,
        AgentName agent,
        TransportType transportType,
        ShippingServiceName shippingService,
        Currency currency) {

    public ProviderCommercial {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static ProviderCommercial create(
            ProviderType providerType,
            IsoStatus isoStatus,
            AgentName agent,
            TransportType transportType,
            ShippingServiceName shippingService,
            Currency currency) {
        // Only the fields the ERP write path has no fallback for are required: ESTISO and
        // CODDIV. The provider type falls back to PROVIDER (ACREEDOR = false), the agent to
        // CODREP = NONE and the shipping service to 'Portes Pagados' (TIPPOR).
        require(isoStatus, "isoStatus");
        require(currency, "currency");
        return new ProviderCommercial(
                providerType, isoStatus, agent,
                transportType, shippingService, currency);
    }

    private static <T> T require(T value, String fieldName) {
        if (value == null) {
            throw new InvalidProviderException(fieldName);
        }
        return value;
    }
}
