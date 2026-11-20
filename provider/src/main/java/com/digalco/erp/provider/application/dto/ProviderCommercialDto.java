package com.digalco.erp.provider.application.dto;

import com.digalco.erp.provider.domain.valueobjects.IsoStatus;
import com.digalco.erp.provider.domain.valueobjects.ProviderCommercial;
import com.digalco.erp.provider.domain.valueobjects.ProviderType;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = ProviderSchemaDescriptions.PROVIDER_COMMERCIAL_DESC)
public record ProviderCommercialDto(

        @Schema(description = "Tipo de proveedor (PROVIDER, CREDITOR, CARRIER). Token de dominio en inglés; un valor desconocido se rechaza con 400.", example = "PROVIDER")
        String providerType,

        @Schema(description = "Estado ISO del proveedor (NONE, CERTIFICATE_APPROVED, HISTORY_APPROVED, TRIAL_APPROVED, REJECTED_APPROVED, REJECTED). Token de dominio en inglés; un valor desconocido se rechaza con 400.", example = "NONE")
        String isoStatus,

        @Schema(description = "Agente comercial del proveedor", example = "DIGALCO")
        String agent,

        @Schema(description = "Tipo de portes del proveedor (PAID = pagados, DUE = debidos)", example = "PAID")
        TransportType transportType,

        @Schema(description = "Servicio de envío del proveedor (texto libre). Se escribe literalmente en la columna TIPPOR del ERP Externo; si es nulo o está en blanco, el bridge escribe 'Portes Pagados'. Un valor en blanco se rechaza con 422 (InvalidNameException).", example = "Portes Pagados")
        String shippingService,

        @Schema(type = "string",
                allowableValues = {"EUR", "GBP", "USD"},
                example = "EUR",
                description = "Código ISO 4217 de la divisa de facturación del proveedor. Null en el payload se interpreta como 'EUR' por convención Datom. Valores fuera del conjunto cerrado se rechazan con 422 (InvalidCurrencyException).")
        String currencyCode
) {

    public static ProviderCommercialDto from(ProviderCommercial commercial) {
        return new ProviderCommercialDto(
                commercial.providerType() == null ? null : commercial.providerType().name(),
                commercial.isoStatus() == null ? null : commercial.isoStatus().name(),
                commercial.agent() == null ? null : commercial.agent().value(),
                commercial.transportType(),
                commercial.shippingService() == null ? null : commercial.shippingService().value(),
                commercial.currency() == null ? null : commercial.currency().name()
        );
    }

    public ProviderCommercial toDomain() {
        String rawCurrency = currencyCode == null ? "EUR" : currencyCode;
        Currency resolvedCurrency = Currency.fromCode(rawCurrency);
        return ProviderCommercial.create(
                providerType == null ? null : ProviderType.parse(providerType),
                IsoStatus.parse(isoStatus),
                AgentName.create(agent),
                transportType,
                ShippingServiceName.create(shippingService),
                resolvedCurrency);
    }
}
