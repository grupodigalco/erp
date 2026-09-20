package com.digalco.erp.customer.application.dto;

import com.digalco.erp.shared.domain.valueobjects.BillingType;
import com.digalco.erp.shared.domain.valueobjects.TransportType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;

import java.math.BigDecimal;
import java.util.List;

/**
 * Datos comerciales del cliente: cadencia de facturación, forma de pago,
 * días de vencimiento, riesgo crediticio, tipo de cliente, agente, portes
 * y servicio de envío.
 */
@Schema(description = "Datos comerciales y de facturación del cliente.")
public record CustomerCommercialDto(

        @Schema(description = "Cadencia de facturación aplicada por el ERP Externo")
        BillingType billingType,

        @Schema(description = "Forma de pago del cliente por nombre. Datom y ERP Externo deben compartir el mismo nombre exacto; no requiere mapeo en el bridge.", example = "Recibo 30 días")
        String paymentMethod,

        @Schema(description = "Días fijos de vencimiento del cliente dentro del mes (1-31). Lista abierta: la limitación actual del ERP Externo (2 días) se aplica en su adapter, no en el DTO.", example = "[15, 30]")
        List<Integer> paymentDays,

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
        String shippingService
) {

    /**
     * Builds a DTO from a domain {@link com.digalco.erp.customer.domain.valueobjects.CustomerCommercial}.
     * All fields are already primitive in the domain VO; the mapping is
     * a pass-through.
     */
    public static CustomerCommercialDto from(com.digalco.erp.customer.domain.valueobjects.CustomerCommercial commercial) {
        return new CustomerCommercialDto(
                commercial.billingType(),
                commercial.paymentMethod(),
                commercial.paymentDays(),
                commercial.creditRisk(),
                commercial.customerType(),
                commercial.agent(),
                commercial.transportType(),
                commercial.shippingService()
        );
    }
}
