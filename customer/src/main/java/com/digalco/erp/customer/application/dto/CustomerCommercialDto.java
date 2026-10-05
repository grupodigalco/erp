package com.digalco.erp.customer.application.dto;

import com.digalco.erp.customer.domain.valueobjects.CreditRisk;
import com.digalco.erp.customer.domain.valueobjects.Currency;
import com.digalco.erp.customer.domain.valueobjects.CustomerCommercial;
import com.digalco.erp.customer.domain.valueobjects.CustomerTypeName;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;

import java.math.BigDecimal;

@Schema(description = "Datos comerciales y de facturación del cliente (sin forma de pago, que va aparte).")
public record CustomerCommercialDto(

        @Schema(description = "Cadencia de facturación aplicada por el ERP Externo")
        BillingType billingType,

        @Schema(description = "Riesgo crediticio máximo autorizado para el cliente (importe en euros, 2 decimales). El formato JSON es estándar (punto decimal); el mapeo al ERP Externo se resuelve fuera del DTO.", example = "1500.00")
        @Digits(integer = 13, fraction = 2)
        BigDecimal creditRisk,

        @Schema(description = "Tipo de cliente por nombre. Datom y ERP Externo deben compartir el mismo nombre exacto; el bridge lo busca en la tabla de tipos de cliente del ERP Externo.", example = "Cliente Final")
        String customerType,

        @Schema(description = "Agente comercial asignado al cliente por nombre. Datom y ERP Externo deben compartir el mismo nombre exacto; el bridge lo busca en la tabla de agentes del ERP Externo.", example = "Zoca")
        String agent,

        @Schema(description = "Tipo de portes del cliente (PAID = pagados, DUE = debidos). El tercer caso del ERP Externo futuro (asumidos) se deriva en el mapeador, no se modela en el DTO.", example = "PAID")
        TransportType transportType,

        @Schema(description = "Servicio de envío del cliente (texto libre de Datom). El ERP Externo actual no gestiona envíos, por lo que el bridge siempre mapea este valor a 'Servicio Normal'. Si el ERP Externo futuro requiere sincronizar servicios de envío, este campo será el origen.", example = "Servicio Normal")
        String shippingService,

        @Schema(type = "string",
                allowableValues = {"EUR", "GBP", "USD"},
                example = "EUR",
                description = "Código ISO 4217 de la divisa de facturación del cliente. El bridge traduce este código al campo CODDIV del ERP Externo (EUR → tres espacios, USD → '002', GBP → '003'). Valores fuera del conjunto cerrado se rechazan con 422 (InvalidCurrencyException). Null en el payload se interpreta como 'EUR' por convención Datom.")
        String currencyCode
) {

    public static CustomerCommercialDto from(CustomerCommercial commercial) {
        return new CustomerCommercialDto(
                commercial.billingType(),
                commercial.creditRisk() == null ? null : commercial.creditRisk().amount(),
                commercial.customerType() == null ? null : commercial.customerType().value(),
                commercial.agent() == null ? null : commercial.agent().value(),
                commercial.transportType(),
                commercial.shippingService() == null ? null : commercial.shippingService().value(),
                commercial.currency() == null ? null : commercial.currency().name()
        );
    }

    public CustomerCommercial toDomain() {
        String rawCurrency = currencyCode == null ? "EUR" : currencyCode;
        Currency resolvedCurrency = Currency.fromCode(rawCurrency);
        return CustomerCommercial.create(
                billingType,
                CreditRisk.of(creditRisk),
                CustomerTypeName.create(customerType),
                AgentName.create(agent),
                transportType,
                ShippingServiceName.create(shippingService),
                resolvedCurrency);
    }
}