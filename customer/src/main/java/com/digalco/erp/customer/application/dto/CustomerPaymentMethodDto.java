package com.digalco.erp.customer.application.dto;

import com.digalco.erp.customer.domain.valueobjects.CustomerPaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.PaymentDay;
import com.digalco.erp.shared.domain.valueobjects.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.PaymentMethodName;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

import java.util.ArrayList;
import java.util.List;

/**
 * Forma de pago del cliente: nombre (verbatim contra Wingest), lista
 * opcional de días fijos de vencimiento dentro del mes y, opcionalmente,
 * el par de condiciones de pago en cuotas
 * ({@code intervalDays} + {@code numberOfPayments}).
 *
 * <p>El array {@code paymentDays} se valida en el dominio
 * ({@code 1..31}, sin duplicados, ordenado ascendentemente); los dos
 * campos de cuotas se validan en sus propios VOs ({@code [1, 999]}). El
 * DTO no impone ninguna restricción de tamaño porque las limitaciones
 * del ERP Externo (2 días en {@code paymentDays}) son del adapter, no
 * del contrato HTTP.</p>
 */
@Schema(description = "Forma de pago del cliente: nombre, días fijos de vencimiento opcionales y, si aplica, el par de condiciones de pago en cuotas (intervalDays + numberOfPayments).")
public record CustomerPaymentMethodDto(

        @NotBlank
        @Schema(description = "Nombre exacto de la forma de pago tal como aparece en la tabla del ERP Externo.", example = "Recibo 30 días")
        String paymentMethod,

        @Schema(description = "Días fijos de vencimiento dentro del mes (1..31). Lista opcional — los clientes sin días fijos son los más habituales (la fecha de vencimiento se calcula sumando el plazo al emisor).", example = "[5, 20]")
        List<Integer> paymentDays,

        @Schema(description = "Días entre pagos consecutivos (próximo vencimiento − vencimiento anterior). Opcional. Ejemplo: 'Recibo 30/60 días' → 30. Rango válido: [1, 999].", example = "30", nullable = true)
        Integer intervalDays,

        @Schema(description = "Número total de vencimientos que componen la forma de pago. Opcional. Ejemplo: 'Recibo 30 días' → 1; 'Recibo 30/60 días' → 2. Rango válido: [1, 999].", example = "2", nullable = true)
        Integer numberOfPayments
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
     *       carry no payment-days list);</li>
     *   <li>{@code intervalDays} → {@code int} or {@code null} when the
     *       VO is {@code null} (no installment schedule);</li>
     *   <li>{@code numberOfPayments} → {@code int} or {@code null} when
     *       the VO is {@code null} (no installment schedule).</li>
     * </ul>
     */
    public static CustomerPaymentMethodDto from(CustomerPaymentMethod paymentMethod) {
        PaymentMethodName name = paymentMethod.paymentMethod();
        PaymentDays days = paymentMethod.paymentDays();
        PaymentIntervalDays interval = paymentMethod.intervalDays();
        NumberOfPayments count = paymentMethod.numberOfPayments();
        List<Integer> rawDays = null;
        if (days != null && !days.values().isEmpty()) {
            rawDays = new ArrayList<>(days.values().size());
            for (PaymentDay d : days.values()) {
                rawDays.add(d.value());
            }
        }
        return new CustomerPaymentMethodDto(
                name == null ? null : name.value(),
                rawDays,
                interval == null ? null : interval.value(),
                count == null ? null : count.value());
    }
}
