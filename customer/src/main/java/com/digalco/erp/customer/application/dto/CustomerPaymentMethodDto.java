package com.digalco.erp.customer.application.dto;

import com.digalco.erp.customer.domain.valueobjects.CustomerPaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.PaymentDay;
import com.digalco.erp.shared.domain.valueobjects.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.PaymentMethodName;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

import java.util.ArrayList;
import java.util.List;

/**
 * Forma de pago del cliente: nombre (verbatim contra Wingest) y, opcionalmente,
 * lista de días fijos de vencimiento dentro del mes.
 *
 * <p>El array {@code paymentDays} se valida en el dominio ({@code 1..31}, sin
 * duplicados, ordenado ascendentemente); el DTO no impone ninguna restricción
 * de tamaño porque la limitación del ERP Externo actual (2 días) es del
 * adapter, no del contrato HTTP.</p>
 */
@Schema(description = "Forma de pago del cliente y, si aplica, días fijos de vencimiento.")
public record CustomerPaymentMethodDto(

        @NotBlank
        @Schema(description = "Nombre exacto de la forma de pago tal como aparece en la tabla del ERP Externo.", example = "Recibo 30 días")
        String paymentMethod,

        @Schema(description = "Días fijos de vencimiento dentro del mes (1..31). Lista opcional — los clientes sin días fijos son los más habituales (la fecha de vencimiento se calcula sumando el plazo al emisor).", example = "[5, 20]")
        List<Integer> paymentDays
) {

    /**
     * Builds a DTO from a domain {@link CustomerPaymentMethod}. Unwraps
     * the inner VOs to their primitive form so Jackson can serialise the
     * payload directly:
     * <ul>
     *   <li>{@code paymentMethod} → {@code paymentMethod.value()} or
     *       {@code null} when the VO is {@code null};</li>
     *   <li>{@code paymentDays} → {@code List<Integer>} or {@code null} when
     *       the VO is {@code null} or empty (the empty-list case is collapsed
     *       to {@code null} to keep the wire shape minimal — most customers
     *       carry no payment-days list).</li>
     * </ul>
     */
    public static CustomerPaymentMethodDto from(CustomerPaymentMethod paymentMethod) {
        PaymentMethodName name = paymentMethod.paymentMethod();
        PaymentDays days = paymentMethod.paymentDays();
        List<Integer> rawDays = null;
        if (days != null && !days.values().isEmpty()) {
            rawDays = new ArrayList<>(days.values().size());
            for (PaymentDay d : days.values()) {
                rawDays.add(d.value());
            }
        }
        return new CustomerPaymentMethodDto(
                name == null ? null : name.value(),
                rawDays);
    }
}
