package com.digalco.erp.customer.application.dto;

import com.digalco.erp.customer.domain.valueobjects.CustomerPaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.payment.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDay;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

import java.util.ArrayList;
import java.util.List;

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

    public CustomerPaymentMethod toDomain() {
        return CustomerPaymentMethod.create(
                PaymentMethodName.create(paymentMethod),
                PaymentDays.of(paymentDays),
                intervalDays == null ? null : PaymentIntervalDays.create(intervalDays),
                numberOfPayments == null ? null : NumberOfPayments.create(numberOfPayments));
    }
}
